const { createHash, randomBytes, randomUUID, scryptSync, timingSafeEqual } = require("node:crypto");
const { initializeApp } = require("firebase-admin/app");
const { getFirestore, FieldValue, Timestamp } = require("firebase-admin/firestore");
const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { onDocumentUpdated } = require("firebase-functions/v2/firestore");
const { dayNumber, nextDate } = require("./recurrence");

initializeApp();
const db = getFirestore();
const stamp = () => FieldValue.serverTimestamp();
const invalid = (message) => { throw new HttpsError("invalid-argument", message); };
const denied = () => { throw new HttpsError("permission-denied", "Você não tem acesso a esta operação."); };
const text = (value, max = 120) => {
  if (typeof value !== "string" || !value.trim() || value.trim().length > max) invalid("Campo inválido.");
  return value.trim();
};
const id = (value) => {
  if (typeof value !== "string" || !/^[A-Za-z0-9_-]{1,128}$/.test(value)) invalid("Identificador inválido.");
  return value;
};
const tokenHash = (token) => {
  if (typeof token !== "string" || !/^[A-Za-z0-9_-]{43}$/.test(token)) invalid("Convite inválido.");
  return createHash("sha256").update(token).digest("hex");
};
const membership = (uid, space) => db.doc(`users/${uid}/memberships/${space}`);
const read = async (tx, ref) => (await tx.get(ref)).data();
const requireActive = (data) => {
  if (!data || data.status !== "active") denied();
};
const requireRevision = (data, expected) => {
  if (data.revision !== expected) throw new HttpsError("aborted", "O conteúdo mudou. Abra a edição novamente.");
};
const localDate = (timeZone) => {
  const formatter = new Intl.DateTimeFormat("en", { timeZone, year: "numeric", month: "2-digit", day: "2-digit" });
  const parts = Object.fromEntries(formatter.formatToParts(new Date()).map(({ type, value }) => [type, value]));
  return `${parts.year}-${parts.month}-${parts.day}`;
};
const date = (value) => {
  try { dayNumber(value); } catch (error) { invalid(error.message); }
  return value;
};
const pin = (value) => {
  if (typeof value !== "string" || !/^\d{6}$/.test(value)) invalid("Use um PIN de seis dígitos.");
  return value;
};
const isAdmin = (member) => member?.role === "admin" || member?.role === "owner";

/** Creates an active space and both membership records atomically. */
async function createSpace(uid, data, displayName) {
  const name = text(data.name);
  const timeZone = text(data.timeZone);
  try { localDate(timeZone); } catch { invalid("Fuso horário inválido."); }
  const salt = randomBytes(16).toString("hex");
  const verifier = scryptSync(pin(data.pin), salt, 32).toString("hex");
  const space = db.collection("spaces").doc();
  const batch = db.batch();
  batch.create(space, { name, timeZone, status: "active", createdByUid: uid, createdAt: stamp(), updatedAt: stamp() });
  batch.create(space.collection("members").doc(uid), { role: "admin", joinedAt: stamp(), ...(displayName ? { displayName } : {}) });
  batch.create(membership(uid, space.id), { joinedAt: stamp() });
  batch.create(space.collection("private").doc("inviteSettings"), { pinVerifier: { salt, verifier } });
  await batch.commit();
  return { id: space.id };
}

/** Consumes an unexpired invite and creates both membership records in one transaction. */
async function acceptInvite(uid, data, displayName) {
  const ref = db.collection("invites").doc(tokenHash(data.token));
  const suppliedPin = pin(data.pin);
  const attempt = ref.collection("attempts").doc(uid);
  await db.runTransaction(async (tx) => {
    const invite = await read(tx, ref);
    if (!invite || invite.revokedAt || invite.expiresAt.toMillis() <= Date.now()) denied();
    const previous = await read(tx, attempt);
    const now = Date.now();
    const sameWindow = previous && now - previous.startedAt.toMillis() < 15 * 60_000;
    const count = sameWindow ? previous.count : 0;
    if (count >= 5) throw new HttpsError("resource-exhausted", "Aguarde antes de tentar o PIN novamente.");
    tx.set(attempt, { startedAt: sameWindow ? previous.startedAt : Timestamp.fromMillis(now), count: count + 1 });
  });
  return db.runTransaction(async (tx) => {
    const invite = await read(tx, ref);
    if (!invite || invite.revokedAt || invite.expiresAt.toMillis() <= Date.now()) denied();
    const space = db.collection("spaces").doc(invite.spaceId);
    requireActive(await read(tx, space));
    const member = space.collection("members").doc(uid);
    const alreadyMember = await read(tx, member);
    if (invite.acceptedAt) {
      if (invite.acceptedByUid === uid && alreadyMember) return { id: space.id };
      denied();
    }
    const settings = await read(tx, space.collection("private").doc("inviteSettings"));
    const verifier = settings?.pinVerifier;
    if (!verifier || !timingSafeEqual(
      scryptSync(suppliedPin, verifier.salt, 32), Buffer.from(verifier.verifier, "hex"),
    )) denied();
    if (alreadyMember) return { id: space.id };
    tx.create(member, { role: "member", joinedAt: stamp(), ...(displayName ? { displayName } : {}) });
    tx.create(membership(uid, space.id), { joinedAt: stamp() });
    tx.update(ref, { acceptedAt: stamp(), acceptedByUid: uid });
    tx.delete(attempt);
    return { id: space.id };
  });
}

/** Converts user-supplied task scheduling data into persisted fields. */
const fixedIntervals = new Map([["weekly", 7], ["every30Days", 30], ["every60Days", 60]]);

/** Validates and builds the recurrence payload. */
function schedule(data) {
  const type = data.recurrence;
  if (type !== "once" && type !== "custom" && !fixedIntervals.has(type)) invalid("Recorrência inválida.");
  const dueDate = data.dueDate ? date(data.dueDate) : null;
  if (type !== "once" && !dueDate) invalid("Informe o primeiro vencimento.");
  const recurrence = { type };
  if (type !== "once") recurrence.startDate = dueDate;
  if (type === "custom") {
    if (!Number.isInteger(data.intervalDays) || data.intervalDays < 1 || data.intervalDays > 365) {
      invalid("Informe um intervalo de 1 a 365 dias.");
    }
    recurrence.intervalDays = data.intervalDays;
  }
  if (type === "weekly") recurrence.weekday = ((dayNumber(dueDate) + 3) % 7 + 7) % 7 + 1;
  return { recurrence, openOccurrence: { id: randomUUID(), dueDate } };
}

/** Dispatches authenticated writes and checks the user's live role for every operation. */
exports.spaceCommand = onCall(async ({ auth, data }) => {
  if (!auth) throw new HttpsError("unauthenticated", "Entre na sua conta.");
  if (!data || typeof data !== "object") invalid("Operação inválida.");
  const uid = auth.uid;
  const displayName = typeof auth.token.name === "string" ? auth.token.name.slice(0, 120) : null;
  if (data.action === "createSpace") return createSpace(uid, data, displayName);
  if (data.action === "acceptInvite") return acceptInvite(uid, data, displayName);

  const space = db.collection("spaces").doc(id(data.spaceId));
  const result = await db.runTransaction(async (tx) => {
    const current = await read(tx, space);
    requireActive(current);
    const actor = await read(tx, space.collection("members").doc(uid));
    if (!actor || !["admin", "owner", "member"].includes(actor.role)) denied();
    if (["renameSpace", "deleteSpace", "promote", "invite", "revoke"].includes(data.action) && !isAdmin(actor)) denied();
    switch (data.action) {
      case "renameSpace":
        tx.update(space, { name: text(data.name), updatedAt: stamp() });
        return {};
      case "deleteSpace":
        tx.update(space, { status: "deleting", updatedAt: stamp() });
        return {};
      case "promote": {
        const target = space.collection("members").doc(id(data.memberUid));
        const membershipData = await read(tx, target);
        if (!membershipData) denied();
        if (!isAdmin(membershipData)) tx.update(target, { role: "admin" });
        return {};
      }
      case "invite": {
        if (!(await read(tx, space.collection("private").doc("inviteSettings")))) invalid("Configure o PIN primeiro.");
        const token = randomBytes(32).toString("base64url");
        tx.create(db.collection("invites").doc(tokenHash(token)), {
          spaceId: space.id, createdByUid: uid, createdAt: stamp(),
          expiresAt: Timestamp.fromMillis(Date.now() + 86_400_000),
        });
        return { token };
      }
      case "revoke": {
        const ref = db.collection("invites").doc(tokenHash(data.token));
        const invite = await read(tx, ref);
        if (invite?.spaceId !== space.id || invite.acceptedAt) denied();
        tx.update(ref, { revokedAt: stamp() });
        return {};
      }
      case "createList": {
        const list = space.collection("lists").doc();
        tx.create(list, { title: text(data.title), status: "active", revision: 1, createdAt: stamp(), updatedAt: stamp() });
        return { id: list.id };
      }
    }

    const list = space.collection("lists").doc(id(data.listId));
    const listData = await read(tx, list);
    requireActive(listData);
    switch (data.action) {
      case "renameList":
      case "deleteList":
        requireRevision(listData, data.revision);
        tx.update(list, {
          ...(data.action === "deleteList" ? { status: "deleting" } : { title: text(data.title) }),
          revision: listData.revision + 1, updatedAt: stamp(),
        });
        return {};
      case "createCategory":
        tx.create(list.collection("categories").doc(), { name: text(data.name) });
        return {};
    }
    const task = data.action === "createTask"
      ? list.collection("tasks").doc() : list.collection("tasks").doc(id(data.taskId));
    const item = await read(tx, task);
    if (data.action === "createTask" || data.action === "editTask") {
      const categoryId = data.categoryId ? id(data.categoryId) : null;
      if (categoryId && !(await read(tx, list.collection("categories").doc(categoryId)))) invalid("Categoria inválida.");
      const fields = { title: text(data.title), categoryId, updatedAt: stamp() };
      if (!item && data.action === "createTask") {
        tx.create(task, { ...fields, ...schedule(data), revision: 1, createdAt: stamp() });
      } else {
        if (!item) denied();
        requireRevision(item, data.revision);
        tx.update(task, { ...fields, ...(data.reschedule === true ? schedule(data) : {}), revision: item.revision + 1 });
      }
      return {};
    }
    if (!item) denied();
    if (data.action === "deleteTask") {
      requireRevision(item, data.revision);
      tx.delete(task);
      return {};
    }
    if (data.action !== "completeTask") invalid("Operação inválida.");
    if (item.openOccurrence?.id !== data.occurrenceId) return {};
    const type = item.recurrence.type;
    const interval = type === "custom" ? item.recurrence.intervalDays : fixedIntervals.get(type);
    const next = type === "once" ? null : nextDate(item.recurrence.startDate, interval, localDate(current.timeZone));
    tx.update(task, {
      openOccurrence: next ? { id: randomUUID(), dueDate: next } : null,
      lastCompletion: { occurrenceId: data.occurrenceId, completedByUid: uid, completedAt: stamp(), dueDate: item.openOccurrence.dueDate },
      revision: item.revision + 1, updatedAt: stamp(),
    });
    return {};
  });
  return result;
});

/** Removes children before the parent so retries still find the index cleanup work. */
exports.cleanupSpace = onDocumentUpdated({ document: "spaces/{spaceId}", retry: true }, async (event) => {
  const space = event.data?.after.ref;
  if (!space || (await space.get()).data()?.status !== "deleting") return;
  const writer = db.bulkWriter();
  const members = await space.collection("members").get();
  const invites = await db.collection("invites").where("spaceId", "==", space.id).get();
  const removals = members.docs.map((doc) => writer.delete(membership(doc.id, space.id)));
  await Promise.all([writer.close(), ...removals]);
  for (const invite of invites.docs) {
    await db.recursiveDelete(invite.ref.collection("attempts"));
    await invite.ref.delete();
  }
  for (const collection of await space.listCollections()) await db.recursiveDelete(collection);
  await space.delete();
});

/** Finishes list removal after its status stops live reads and writes. */
exports.cleanupList = onDocumentUpdated({
  document: "spaces/{spaceId}/lists/{listId}", retry: true,
}, async (event) => {
  const list = event.data?.after.ref;
  if (!list || (await list.get()).data()?.status !== "deleting") return;
  for (const collection of await list.listCollections()) await db.recursiveDelete(collection);
  await list.delete();
});
