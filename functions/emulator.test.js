const test = require("node:test");
const assert = require("node:assert/strict");
const { randomUUID } = require("node:crypto");

const project = "demo-ourspace";
const enabled = process.env.OURSPACE_EMULATOR_TEST === "1";
const authBase = "http://127.0.0.1:9099/identitytoolkit.googleapis.com/v1/accounts";
const functionUrl = `http://127.0.0.1:5001/${project}/us-central1/spaceCommand`;
const documents = `http://127.0.0.1:8080/v1/projects/${project}/databases/(default)/documents`;

async function request(url, { token, body, method } = {}) {
  const response = await fetch(url, {
    method: method ?? (body ? "POST" : "GET"),
    headers: {
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...(body ? { "Content-Type": "application/json" } : {}),
    },
    ...(body ? { body: JSON.stringify(body) } : {}),
  });
  return { status: response.status, body: await response.json() };
}

async function account(label) {
  const email = `${label}-${randomUUID()}@example.test`;
  const password = "only-for-local-testing";
  await request(`${authBase}:signUp?key=local`, { body: { email, password, returnSecureToken: true } });
  const signin = await request(`${authBase}:signInWithPassword?key=local`, {
    body: { email, password, returnSecureToken: true },
  });
  assert.equal(signin.status, 200);
  return signin.body;
}

const call = (user, action, fields = {}) => request(functionUrl, {
  token: user.idToken, body: { data: { action, ...fields } },
});
async function ok(user, action, fields) {
  const output = await call(user, action, fields);
  assert.equal(output.status, 200, JSON.stringify(output.body));
  return output.body.result;
}
const get = (user, path) => request(`${documents}/${path}`, { token: user.idToken });

test("authenticated collaboration, role changes, recurrence and cleanup", { skip: !enabled }, async () => {
  const [owner, guest, outsider] = await Promise.all(["owner", "guest", "outsider"].map(account));
  const created = await ok(owner, "createSpace", { name: "Casa", timeZone: "America/Fortaleza", pin: "123456" });
  const spaceId = created.id;
  const scope = { spaceId };
  const spacePath = `spaces/${spaceId}`;
  assert.equal((await get(outsider, spacePath)).status, 403);
  assert.equal((await get(owner, `users/${owner.localId}/memberships/${spaceId}`)).status, 200);
  assert.equal((await call(owner, "promote", { ...scope, memberUid: guest.localId })).status, 403);
  assert.equal((await request(`${documents}/${spacePath}`, {
    token: owner.idToken, method: "PATCH", body: { fields: { name: { stringValue: "Direto" } } },
  })).status, 403);

  const revoked = await ok(owner, "invite", scope);
  await ok(owner, "revoke", { ...scope, token: revoked.token });
  assert.equal((await call(guest, "acceptInvite", { token: revoked.token, pin: "123456" })).status, 403);
  const expired = await ok(owner, "invite", scope);
  const hash = require("node:crypto").createHash("sha256").update(expired.token).digest("hex");
  assert.equal((await request(`${documents}/invites/${hash}?updateMask.fieldPaths=expiresAt`, {
    token: "owner", method: "PATCH", body: { fields: { expiresAt: { timestampValue: "2000-01-01T00:00:00Z" } } },
  })).status, 200);
  assert.equal((await call(guest, "acceptInvite", { token: expired.token, pin: "123456" })).status, 403);
  const invite = await ok(owner, "invite", scope);
  assert.equal((await call(guest, "acceptInvite", { token: invite.token, pin: "000000" })).status, 403);
  await ok(guest, "acceptInvite", { token: invite.token, pin: "123456" });
  assert.equal((await call(outsider, "acceptInvite", { token: invite.token, pin: "123456" })).status, 403);

  const { id: listId } = await ok(guest, "createList", { ...scope, title: "Rotina" });
  const listScope = { ...scope, listId };
  await ok(guest, "createTask", { ...listScope, title: "Limpar", recurrence: "weekly", dueDate: "2026-11-02" });
  const tasksPath = `${spacePath}/lists/${listId}/tasks`;
  const tasks = (await get(owner, tasksPath)).body.documents;
  assert.equal(tasks.length, 1);
  const taskId = tasks[0].name.split("/").at(-1);
  const occurrenceId = tasks[0].fields.openOccurrence.mapValue.fields.id.stringValue;
  const completion = { ...listScope, taskId, occurrenceId };
  await Promise.all([ok(owner, "completeTask", completion), ok(guest, "completeTask", completion)]);
  const completed = await get(owner, `${tasksPath}/${taskId}`);
  assert.equal(completed.body.fields.revision.integerValue, "2");
  assert.equal(completed.body.fields.lastCompletion.mapValue.fields.occurrenceId.stringValue, occurrenceId);

  assert.equal((await call(guest, "deleteSpace", scope)).status, 403);
  await ok(owner, "promote", { ...scope, memberUid: guest.localId });
  await ok(guest, "renameSpace", { ...scope, name: "Casa em família" });
  await ok(guest, "invite", scope);
  await ok(guest, "deleteSpace", scope);
  assert.equal((await get(owner, spacePath)).status, 403);

  for (let i = 0; i < 30; i++) {
    const remaining = await Promise.all([owner, guest].map((u) => get(u, `users/${u.localId}/memberships/${spaceId}`)));
    if (remaining.every((value) => value.status === 404)) return;
    await new Promise((resolve) => setTimeout(resolve, 500));
  }
  assert.fail("O trabalho de exclusão não removeu os índices dos membros.");
});
