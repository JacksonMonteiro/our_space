const test = require("node:test");
const assert = require("node:assert/strict");
const { randomBytes } = require("node:crypto");

const project = "demo-ourspace";
const base = `http://127.0.0.1:8080/v1/projects/${project}/databases/(default)/documents`;
const full = (path) => `projects/${project}/databases/(default)/documents/${path}`;
const auth = "http://127.0.0.1:9099/identitytoolkit.googleapis.com/v1/accounts";
const token = () => randomBytes(32).toString("base64url");
const pin = "001234";

async function send(url, bearer, body, method = body ? "POST" : "GET") {
  const response = await fetch(url, {
    method,
    headers: { "Content-Type": "application/json", ...(bearer ? { Authorization: `Bearer ${bearer}` } : {}) },
    body: body ? JSON.stringify(body) : undefined,
  });
  return { status: response.status, body: await response.json() };
}
async function account() {
  const result = await send(`${auth}:signUp?key=local`, null, {
    email: `${token()}@example.test`, password: "emulator-only", returnSecureToken: true,
  });
  assert.equal(result.status, 200, JSON.stringify(result.body));
  return { uid: result.body.localId, auth: result.body.idToken };
}
const field = (value) => {
  if (value === null) return { nullValue: null };
  if (typeof value === "number") return { integerValue: String(value) };
  if (typeof value === "object") return { mapValue: { fields: fields(value) } };
  return { stringValue: value };
};
const fields = (values) => Object.fromEntries(Object.entries(values).map(([key, value]) => [key, field(value)]));
const times = (...names) => names.map((fieldPath) => ({ fieldPath, setToServerValue: "REQUEST_TIME" }));
const create = (path, values, ...stamps) => ({
  update: { name: full(path), fields: fields(values) },
  updateTransforms: times(...stamps),
  currentDocument: { exists: false },
});
const patch = (path, values, ...stamps) => ({
  update: { name: full(path), fields: fields(values) },
  updateMask: { fieldPaths: Object.keys(values) },
  updateTransforms: times(...stamps),
  currentDocument: { exists: true },
});
const commit = (user, writes) => send(`${base}:commit`, user.auth, { writes });
const get = (user, path) => send(`${base}/${path}`, user?.auth);
async function expect(operation, status) {
  const result = await operation;
  assert.equal(result.status, status, JSON.stringify(result.body));
  return result.body;
}

test("criação e convites Spark são atômicos e protegidos pelas regras", {
  skip: process.env.OURSPACE_SPARK_TEST !== "1",
}, async () => {
  const [admin, guest, outsider] = await Promise.all([account(), account(), account()]);
  const id = token();
  const space = `spaces/${id}`;
  const member = (user) => `${space}/members/${user.uid}`;
  const index = (user) => `users/${user.uid}/memberships/${id}`;
  const spaceWrite = create(space, {
    name: "Casa", timeZone: "America/Fortaleza", pin, status: "active", createdByUid: admin.uid,
  }, "createdAt", "updatedAt");
  await expect(commit(admin, [spaceWrite]), 403);
  await expect(commit(admin, [
    spaceWrite, create(member(admin), { role: "admin" }, "joinedAt"), create(index(admin), {}, "joinedAt"),
  ]), 200);
  await expect(get(admin, space), 200);
  await expect(get(guest, space), 403);
  await expect(get(guest, `${space}/lists/example`), 403);
  await expect(get(guest, member(guest)), 404);

  const issue = (user, key) => commit(user, [create(`invites/${key}`, {
    spaceId: id, createdByUid: user.uid, revokedAt: null, acceptedAt: null, acceptedByUid: null,
  }, "createdAt")]);
  const key = token();
  const invite = `invites/${key}`;
  await expect(issue(guest, key), 403);
  await expect(issue(admin, key), 200);
  await expect(get(null, invite), 403);
  await expect(get(guest, invite), 200);
  await expect(get(guest, "invites"), 403);
  await expect(commit(guest, [patch(invite, {}, "revokedAt")]), 403);
  const proof = (user, inviteKey = key) => `invites/${inviteKey}/acceptance/${user.uid}`;
  const acceptance = (user, input, role = "member", inviteKey = key) => [
    create(proof(user, inviteKey), { pin: input }),
    patch(`invites/${inviteKey}`, { acceptedByUid: user.uid }, "acceptedAt"),
    create(member(user), { role, sourceInvite: inviteKey }, "joinedAt"),
    create(index(user), { sourceInvite: inviteKey }, "joinedAt"),
  ];
  await expect(commit(guest, [acceptance(guest, pin)[0]]), 403);
  await expect(commit(guest, [acceptance(guest, pin)[2]]), 403);
  await expect(commit(guest, acceptance(guest, pin).slice(0, -1)), 403);
  await expect(commit(guest, acceptance(guest, pin, "admin")), 403);
  await expect(commit(guest, acceptance(guest, "000000")), 403);
  const afterFailure = await expect(get(guest, invite), 200);
  assert.equal(afterFailure.fields.acceptedByUid.nullValue, null);
  await expect(get(guest, index(guest)), 404);
  await expect(get(guest, space), 403);

  const expired = token();
  await expect(issue(admin, expired), 200);
  await expect(send(`${base}/invites/${expired}?updateMask.fieldPaths=createdAt`, "owner", {
    fields: { createdAt: { timestampValue: "2000-01-01T00:00:00Z" } },
  }, "PATCH"), 200);
  await expect(commit(guest, acceptance(guest, pin, "member", expired)), 403);
  const revoked = token();
  await expect(issue(admin, revoked), 200);
  await expect(commit(admin, [patch(`invites/${revoked}`, {}, "revokedAt")]), 200);
  await expect(commit(guest, acceptance(guest, pin, "member", revoked)), 403);

  const results = await Promise.all([guest, outsider].map((user) => commit(user, acceptance(user, pin))));
  assert.deepEqual(results.map(({ status }) => status).sort(), [200, 403]);
  const winner = results[0].status === 200 ? guest : outsider;
  const loser = winner === guest ? outsider : guest;
  await expect(get(winner, space), 200);
  await expect(get(winner, index(winner)), 200);
  await expect(get(winner, proof(winner)), 403);
  await expect(commit(winner, [{ delete: full(proof(winner)) }]), 200);
  await expect(get(loser, space), 403);
  await expect(commit(loser, acceptance(loser, pin)), 403);
});

test("listas e tarefas Spark respeitam associação, revisões, conclusão única e exclusão em lotes", {
  skip: process.env.OURSPACE_SPARK_TEST !== "1",
}, async () => {
  const [admin, guest, outsider] = await Promise.all([account(), account(), account()]);
  const id = token();
  const space = `spaces/${id}`;
  const member = (user) => `${space}/members/${user.uid}`;
  const index = (user) => `users/${user.uid}/memberships/${id}`;
  await expect(commit(admin, [
    create(space, { name: "Casa", timeZone: "America/Fortaleza", pin, status: "active", createdByUid: admin.uid },
      "createdAt", "updatedAt"),
    create(member(admin), { role: "admin" }, "joinedAt"),
    create(index(admin), {}, "joinedAt"),
  ]), 200);
  const key = token();
  const invite = `invites/${key}`;
  await expect(commit(admin, [create(invite, { spaceId: id, createdByUid: admin.uid,
    revokedAt: null, acceptedAt: null, acceptedByUid: null }, "createdAt")]), 200);
  await expect(commit(guest, [
    create(`${invite}/acceptance/${guest.uid}`, { pin }),
    patch(invite, { acceptedByUid: guest.uid }, "acceptedAt"),
    create(member(guest), { role: "member", sourceInvite: key }, "joinedAt"),
    create(index(guest), { sourceInvite: key }, "joinedAt"),
  ]), 200);

  const list = `${space}/lists/limpeza`;
  const other = `${space}/lists/outra`;
  const marker = `${space}/listDeletions/limpeza`;
  const listFields = { title: "Limpeza", revision: 1, status: "active" };
  const newList = (path) => create(path, listFields, "createdAt", "updatedAt");
  await expect(commit(outsider, [newList(list)]), 403);
  await expect(commit(guest, [newList(list), newList(other)]), 200);
  await expect(commit(admin, [patch(list, { title: "Rotina", revision: 2 }, "updatedAt")]), 200);
  await expect(commit(guest, [patch(list, { title: "Revisão antiga", revision: 2 }, "updatedAt")]), 403);
  await expect(commit(guest, [create(`${list}/categories/casa`, { name: "Casa" }),
    create(`${other}/categories/fora`, { name: "Fora" })]), 200);

  const task = `${list}/tasks/semanal`;
  const occurrence = { id: "original", dueDate: "2026-11-30" };
  const weekly = { type: "weekly", startDate: "2026-11-30", weekday: 1 };
  const taskFields = { title: "Lavar", categoryId: "casa", revision: 1, recurrence: weekly, openOccurrence: occurrence };
  await expect(commit(guest, [create(task, { ...taskFields, categoryId: "fora" }, "createdAt", "updatedAt")]), 403);
  await expect(commit(guest, [create(task, taskFields, "createdAt", "updatedAt")]), 200);
  await expect(get(outsider, task), 403);
  const complete = (actor, claimed = actor) => commit(actor, [patch(task, {
    revision: 2, openOccurrence: { id: `new-${actor.uid}`, dueDate: "2026-12-07" },
    lastCompletion: { occurrenceId: "original", completedByUid: claimed.uid, dueDate: occurrence.dueDate },
  }, "updatedAt", "lastCompletion.completedAt")]);
  await expect(complete(guest, admin), 403);
  const completions = await Promise.all([complete(admin), complete(guest)]);
  assert.deepEqual(completions.map(({ status }) => status).sort(), [200, 403]);
  const after = await expect(get(guest, task), 200);
  assert.equal(after.fields.revision.integerValue, "2");
  await expect(commit(guest, [patch(task, { title: "Lavar louça", revision: 3 }, "updatedAt")]), 200);
  const edited = await expect(get(guest, task), 200);
  assert.deepEqual(edited.fields.openOccurrence, after.fields.openOccurrence);

  const anchor = "2026-11-30";
  const ruleCases = [
    ["once", { type: "once" }, 200],
    ["30-days", { type: "every30Days", startDate: anchor }, 200],
    ["60-days", { type: "every60Days", startDate: anchor }, 200],
    ...[1, 365, 0, 366, "45", null].map((intervalDays, i) => [
      `custom-${i}`, { type: "custom", startDate: anchor, intervalDays }, i < 2 ? 200 : 403,
    ]),
  ];
  for (const [id, recurrence, status] of ruleCases) {
    const path = `${other}/tasks/${id}`;
    await expect(commit(guest, [create(path, {
      ...taskFields, categoryId: null, recurrence, openOccurrence: occurrence,
    }, "createdAt", "updatedAt")]), status);
    if (status !== 200) continue;
    const before = await expect(get(admin, path), 200);
    await expect(commit(guest, [patch(path, { title: "Editado", categoryId: "fora", revision: 2 }, "updatedAt")]), 200);
    const after = await expect(get(admin, path), 200);
    assert.deepEqual(after.fields.recurrence, before.fields.recurrence);
    assert.deepEqual(after.fields.openOccurrence, before.fields.openOccurrence);
    await expect(commit(guest, [patch(path, {
      revision: 3,
      openOccurrence: id === "once" ? null : { id: "next", dueDate: "2027-11-30" },
      lastCompletion: { occurrenceId: occurrence.id, completedByUid: guest.uid, dueDate: anchor },
    }, "updatedAt", "lastCompletion.completedAt")]), 200);
    const undo = patch(path, { revision: 4, openOccurrence: occurrence }, "updatedAt");
    undo.updateMask.fieldPaths.push("lastCompletion");
    await expect(commit(guest, [undo]), 200);
    const restored = await expect(get(admin, path), 200);
    assert.deepEqual(restored.fields.openOccurrence, before.fields.openOccurrence);
  }

  const extraTask = (i) => `${list}/tasks/extra-${i}`;
  for (let i = 0; i < 52; i += 4) {
    await expect(commit(admin, Array.from({ length: 4 }, (_, offset) => create(extraTask(i + offset), {
      title: "Avulso", categoryId: null, revision: 1, recurrence: { type: "once" },
      openOccurrence: { id: "initial", dueDate: null },
    }, "createdAt", "updatedAt"))), 200);
  }
  const mark = patch(list, { status: "deleting", revision: 3 }, "updatedAt");
  await expect(commit(guest, [mark]), 403);
  await expect(commit(guest, [mark, create(marker, { status: "pending", title: "Rotina" }, "createdAt")]), 200);
  await expect(commit(guest, [create(`${list}/categories/bloqueada`, { name: "Bloqueada" })]), 403);
  await expect(commit(guest, [{ delete: full(list) }]), 403);
  await expect(get(outsider, marker), 403);
  const remainingTasks = Array.from({ length: 52 }, (_, i) => extraTask(i));
  await expect(commit(guest, remainingTasks.splice(0, 50).map((path) => ({ delete: full(path) }))), 200);
  // Another member can resume after interruption.
  await expect(get(admin, marker), 200);
  await expect(commit(admin, [...remainingTasks, task, `${list}/categories/casa`].map((path) => ({
    delete: full(path),
  }))), 200);
  const finish = patch(marker, { status: "completed" }, "completedAt");
  finish.updateMask.fieldPaths.push("title");
  await expect(commit(admin, [{ delete: full(list) }, finish]), 200);
  await expect(get({ auth: "owner" }, list), 404);
  await expect(get({ auth: "owner" }, task), 404);
  await expect(get({ auth: "owner" }, `${list}/categories/casa`), 404);
  await expect(commit(admin, [newList(list)]), 403);

  const empty = `${space}/lists/vazia`;
  const emptyMarker = `${space}/listDeletions/vazia`;
  await expect(commit(admin, [newList(empty)]), 200);
  await expect(commit(admin, [
    patch(empty, { status: "deleting", revision: 2 }, "updatedAt"),
    create(emptyMarker, { status: "pending", title: "Limpeza" }, "createdAt"),
  ]), 200);
  const finishEmpty = patch(emptyMarker, { status: "completed" }, "completedAt");
  finishEmpty.updateMask.fieldPaths.push("title");
  await expect(commit(admin, [{ delete: full(empty) }, finishEmpty]), 200);
  await expect(get({ auth: "owner" }, empty), 404);
});
