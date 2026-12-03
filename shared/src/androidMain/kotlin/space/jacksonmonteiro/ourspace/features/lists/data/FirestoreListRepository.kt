package space.jacksonmonteiro.ourspace.features.lists.data

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import space.jacksonmonteiro.ourspace.common.data.firestore.firestoreWrite
import space.jacksonmonteiro.ourspace.common.data.firestore.observeDocuments
import space.jacksonmonteiro.ourspace.common.domain.ReadState
import space.jacksonmonteiro.ourspace.common.time.todayIn
import space.jacksonmonteiro.ourspace.features.auth.data.awaitResult
import space.jacksonmonteiro.ourspace.features.lists.domain.*

/** Implementa consultas e operações de listas, categorias e itens no Firebase. */
internal class FirestoreListRepository(private val db: FirebaseFirestore) : ListRepository {
    override fun lists(spaceId: String) = ref(spaceId).collection("lists").whereEqualTo("status", "active").observeDocuments {
        SpaceList(it.id, it.getString("title").orEmpty(), it.getLong("revision") ?: 1)
    }

    /** Observa os itens e lê o marcador de conclusão usado para apresentar recorrências. */
    override fun tasks(spaceId: String, listId: String) = listRef(spaceId, listId).collection("tasks").observeDocuments {
        SpaceTask(
            it.id, it.getString("title").orEmpty(), it.getString("categoryId"),
            it.getString("recurrence.type") ?: "once", it.getString("openOccurrence.id"),
            it.getString("openOccurrence.dueDate"), it.getLong("revision") ?: 1,
            it.getString("lastCompletion.occurrenceId"),
            it.getLong("recurrence.intervalDays")?.toInt(),
        )
    }

    override fun categories(spaceId: String, listId: String) = listRef(spaceId, listId).collection("categories").observeDocuments {
        Category(it.id, it.getString("name").orEmpty())
    }

    override fun pendingListDeletions(spaceId: String) =
        ref(spaceId).collection("listDeletions").whereEqualTo("status", "pending").observeDocuments {
            PendingListDeletion(it.id, it.getString("title") ?: "Lista sem título")
        }

    override suspend fun createList(spaceId: String, title: String): String = firestoreWrite {
        val list = ref(spaceId).collection("lists").document()
        val stamp = FieldValue.serverTimestamp()
        db.runTransaction { tx ->
            tx.set(list, mapOf(
                "title" to title.validTitle(), "status" to "active", "revision" to 1L,
                "createdAt" to stamp, "updatedAt" to stamp,
            ))
            list.id
        }.awaitResult()
    }

    override suspend fun renameList(spaceId: String, list: SpaceList, title: String): Unit = firestoreWrite {
        val target = listRef(spaceId, list.id)
        val name = title.validTitle()
        db.runTransaction<Unit> { tx ->
            tx.get(target).checkRevision(list.revision)
            tx.update(target, mapOf("title" to name, "revision" to list.revision + 1, "updatedAt" to FieldValue.serverTimestamp()))
            Unit
        }.awaitResult()
    }

    override suspend fun deleteList(spaceId: String, list: SpaceList) {
        val target = listRef(spaceId, list.id)
        val marker = deletionRef(spaceId, list.id)
        firestoreWrite {
            db.runTransaction<Unit> { tx ->
                val snapshot = tx.get(target)
                if (snapshot.getString("status") == "deleting") return@runTransaction
                snapshot.checkRevision(list.revision)
                tx.update(target, mapOf(
                    "status" to "deleting", "revision" to list.revision + 1, "updatedAt" to FieldValue.serverTimestamp(),
                ))
                tx.set(marker, mapOf(
                    "status" to "pending", "title" to snapshot.getString("title"),
                    "createdAt" to FieldValue.serverTimestamp(),
                ))
                Unit
            }.awaitResult()
        }
        resumeListDeletion(spaceId, list.id)
    }

    override suspend fun resumeListDeletion(spaceId: String, listId: String): Unit = firestoreWrite {
        val target = listRef(spaceId, listId)
        val marker = deletionRef(spaceId, listId)
        for (name in listOf("tasks", "categories")) {
            val collection = target.collection(name)
            while (true) {
                val page = collection.limit(50).get(Source.SERVER).awaitResult().documents
                if (page.isEmpty()) break
                db.runTransaction<Unit> { tx ->
                    page.forEach { tx.delete(it.reference) }
                    Unit
                }.awaitResult()
            }
        }
        db.runTransaction<Unit> { tx ->
            val status = tx.get(marker).getString("status")
            if (status == "completed") return@runTransaction
            check(status == "pending") { "Esta lista não tem uma exclusão pendente." }
            tx.delete(target)
            tx.update(marker, mapOf(
                "status" to "completed", "completedAt" to FieldValue.serverTimestamp(),
                "title" to FieldValue.delete(),
            ))
            Unit
        }.awaitResult()
    }

    override suspend fun createCategory(spaceId: String, listId: String, name: String): Unit = firestoreWrite {
        val category = listRef(spaceId, listId).collection("categories").document()
        val title = name.validTitle()
        db.runTransaction<Unit> { tx ->
            tx.set(category, mapOf("name" to title))
            Unit
        }.awaitResult()
    }

    override suspend fun createTask(spaceId: String, listId: String, input: TaskInput): Unit = firestoreWrite {
        val item = listRef(spaceId, listId).collection("tasks").document()
        val fields = input.taskFields() + checkNotNull(input.schedule).validate().scheduleFields()
        val stamp = FieldValue.serverTimestamp()
        db.runTransaction<Unit> { tx ->
            tx.set(item, fields + mapOf("revision" to 1L, "createdAt" to stamp))
            Unit
        }.awaitResult()
    }

    override suspend fun editTask(spaceId: String, listId: String, task: SpaceTask, input: TaskInput): Unit = firestoreWrite {
        val item = listRef(spaceId, listId).collection("tasks").document(task.id)
        val schedule = input.schedule?.validate()?.scheduleFields().orEmpty()
        val fields = input.taskFields() + schedule + ("revision" to task.revision + 1)
        db.runTransaction<Unit> { tx ->
            tx.get(item).checkRevision(task.revision)
            tx.update(item, fields)
            Unit
        }.awaitResult()
    }

    override suspend fun deleteTask(spaceId: String, listId: String, task: SpaceTask): Unit = firestoreWrite {
        val item = listRef(spaceId, listId).collection("tasks").document(task.id)
        db.runTransaction<Unit> { tx ->
            tx.get(item).checkRevision(task.revision)
            tx.delete(item)
            Unit
        }.awaitResult()
    }

    override suspend fun completeTask(spaceId: String, listId: String, uid: String, taskId: String, occurrenceId: String): Unit =
        firestoreWrite {
            val item = listRef(spaceId, listId).collection("tasks").document(taskId)
            val nextId = UUID.randomUUID().toString()
            db.runTransaction<Unit> { tx ->
                val snapshot = tx.get(item)
                check(snapshot.exists()) { "Este item não está mais disponível." }
                if (snapshot.getString("openOccurrence.id") != occurrenceId) return@runTransaction
                val zone = checkNotNull(tx.get(ref(spaceId)).getString("timeZone"))
                val recurrence = Recurrence.fromWire(checkNotNull(snapshot.getString("recurrence.type")))
                val next = TaskSchedule(recurrence, snapshot.getString("recurrence.startDate"),
                    snapshot.getLong("recurrence.intervalDays")?.toInt()).nextAfter(todayIn(zone))
                val stamp = FieldValue.serverTimestamp()
                tx.update(item, mapOf(
                    "openOccurrence" to next?.let { mapOf("id" to nextId, "dueDate" to it) },
                    "lastCompletion" to mapOf(
                        "occurrenceId" to occurrenceId,
                        "completedByUid" to uid,
                        "completedAt" to stamp,
                        "dueDate" to snapshot.getString("openOccurrence.dueDate"),
                    ),
                    "revision" to checkNotNull(snapshot.getLong("revision")) + 1, "updatedAt" to stamp,
                ))
                Unit
            }.awaitResult()
        }

    /** Reverte a última conclusão e restaura a ocorrência validada pelo ID. */
    override suspend fun uncompleteTask(spaceId: String, listId: String, taskId: String, occurrenceId: String): Unit =
        firestoreWrite {
            val item = listRef(spaceId, listId).collection("tasks").document(taskId)
            db.runTransaction<Unit> { tx ->
                val snapshot = tx.get(item)
                check(snapshot.exists()) { "Este item não está mais disponível." }
                if (snapshot.getString("lastCompletion.occurrenceId") != occurrenceId) return@runTransaction
                val recurrence = Recurrence.fromWire(checkNotNull(snapshot.getString("recurrence.type")))
                var dueDate = snapshot.getString("lastCompletion.dueDate")
                if (recurrence != Recurrence.Once && dueDate == null) {
                    val space = tx.get(ref(spaceId))
                    val zone = checkNotNull(space.getString("timeZone"))
                    val completedAt = checkNotNull(snapshot.getTimestamp("lastCompletion.completedAt")).toDate()
                    val completionDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                        timeZone = TimeZone.getTimeZone(zone)
                    }.format(completedAt)
                    dueDate = TaskSchedule(recurrence, snapshot.getString("recurrence.startDate"),
                    snapshot.getLong("recurrence.intervalDays")?.toInt())
                        .lastOnOrBefore(completionDate)
                }
                check(recurrence == Recurrence.Once || dueDate != null) {
                    "Não é possível restaurar o prazo desta conclusão antiga."
                }
                val stamp = FieldValue.serverTimestamp()
                tx.update(item, mapOf(
                    "openOccurrence" to mapOf("id" to occurrenceId, "dueDate" to dueDate),
                    "lastCompletion" to FieldValue.delete(),
                    "revision" to checkNotNull(snapshot.getLong("revision")) + 1,
                    "updatedAt" to stamp,
                ))
                Unit
            }.awaitResult()
        }

    private fun deletionRef(spaceId: String, listId: String) =
        ref(spaceId).collection("listDeletions").document(listId)

    private fun String.validTitle(): String = trim().also {
        require(it.length in 1..120) { "Informe um nome de até 120 caracteres." }
    }

    private fun DocumentSnapshot.checkRevision(expected: Long) {
        check(getLong("revision") == expected) { "O conteúdo mudou. Feche e abra a edição novamente." }
    }

    private fun TaskInput.taskFields(): Map<String, Any?> = mapOf(
        "title" to title.validTitle(), "categoryId" to categoryId, "updatedAt" to FieldValue.serverTimestamp(),
    )

    private fun TaskSchedule.scheduleFields(): Map<String, Any> {
        val rule = buildMap {
            put("type", recurrence.wire)
            if (recurrence != Recurrence.Once) put("startDate", checkNotNull(date))
            weekday?.let { put("weekday", it) }
            intervalDays?.let { put("intervalDays", it) }
        }
        return mapOf("recurrence" to rule, "openOccurrence" to mapOf("id" to UUID.randomUUID().toString(), "dueDate" to date))
    }
    private fun ref(id: String) = db.collection("spaces").document(id)
    private fun listRef(id: String, list: String) = ref(id).collection("lists").document(list)

}
