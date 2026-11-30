const { initializeApp } = require("firebase-admin/app");
const { getFirestore } = require("firebase-admin/firestore");

/** Inventories legacy documents. Writes require the explicit --apply option. */
async function migrate(projectId, apply) {
  const db = getFirestore(initializeApp({ projectId }));
  const writer = apply ? db.bulkWriter() : null;
  const writes = [];
  const counts = { spaces: 0, lists: 0, owners: 0 };
  const update = (document, fields, group) => {
    counts[group]++;
    if (writer) writes.push(writer.update(document.ref, fields, { lastUpdateTime: document.updateTime }));
  };
  for (const space of (await db.collection("spaces").get()).docs) {
    if (!space.get("status")) update(space, { status: "active" }, "spaces");
    if (space.get("status") === "deleting") continue;
    for (const list of (await space.ref.collection("lists").get()).docs) {
      if (!list.get("status")) update(list, { status: "active" }, "lists");
    }
    for (const member of (await space.ref.collection("members").where("role", "==", "owner").get()).docs) {
      update(member, { role: "admin" }, "owners");
    }
  }
  if (writer) await Promise.all([writer.close(), ...writes]);
  console.log(JSON.stringify({ projectId, applied: apply, ...counts }));
}

const [projectId, mode, extra] = process.argv.slice(2);
if (!projectId || !["--dry-run", "--apply"].includes(mode) || extra) {
  console.error("Uso: node scripts/migrate-spaces.js <project-id> --dry-run|--apply");
  process.exitCode = 1;
} else {
  migrate(projectId, mode === "--apply").catch((error) => {
    console.error(error.message);
    process.exitCode = 1;
  });
}
