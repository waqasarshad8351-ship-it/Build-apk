package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.CalendarEntry
import com.example.data.model.ContentFormat
import com.example.data.model.CreatorProject
import com.example.data.model.ProjectStatus
import com.example.data.model.ProjectType
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CreatorRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing projects.")
    }

    fun observeProjects(userId: String): Flow<List<CreatorProject>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user read." }
        val path = "users/$uid/projects"
        emitAll(
            db.collection("users").document(uid).collection("projects")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CreatorProject::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeCalendar(userId: String): Flow<List<CalendarEntry>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user read." }
        val path = "users/$uid/calendar"
        emitAll(
            db.collection("users").document(uid).collection("calendar")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CalendarEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.dayNumber }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveProject(project: CreatorProject): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects"
        return try {
            val uid = requireUserId()
            val cleanTitle = project.title.trim().ifBlank { "Untitled Creator Project" }.take(150)
            val cleanCategory = project.category.trim().ifBlank { "General" }.take(40)
            val cleanLang = project.language.trim().ifBlank { "English" }.take(30)
            val cleanFormat = ContentFormat.fromRaw(project.format).name
            val cleanType = ProjectType.fromRaw(project.projectType).name
            val cleanStatus = ProjectStatus.fromRaw(project.status).name
            val cleanDuration = project.durationMinutes.coerceIn(1L, 180L)
            val cleanScript = project.scriptContent.trim().ifBlank { "No content" }.take(40000)

            val docRef = if (project.id.isBlank()) {
                db.collection("users").document(uid).collection("projects").document()
            } else {
                db.collection("users").document(uid).collection("projects").document(project.id)
            }
            docPath = docRef.path

            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "title" to cleanTitle,
                "projectType" to cleanType,
                "category" to cleanCategory,
                "language" to cleanLang,
                "format" to cleanFormat,
                "durationMinutes" to cleanDuration,
                "visualStyle" to project.visualStyle?.trim()?.takeIf { it.isNotEmpty() }?.take(60),
                "hookText" to project.hookText?.trim()?.takeIf { it.isNotEmpty() }?.take(1500),
                "scriptContent" to cleanScript,
                "seoSummary" to project.seoSummary?.trim()?.takeIf { it.isNotEmpty() }?.take(10000),
                "status" to cleanStatus,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProjectStatus(projectId: String, status: ProjectStatus): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/$projectId"
        return try {
            val uid = requireUserId()
            require(projectId.isNotBlank()) { "Project ID must not be blank." }
            val docRef = db.collection("users").document(uid).collection("projects").document(projectId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "status" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProject(projectId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/$projectId"
        return try {
            val uid = requireUserId()
            require(projectId.isNotBlank()) { "Project ID must not be blank." }
            val docRef = db.collection("users").document(uid).collection("projects").document(projectId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveCalendarEntry(entry: CalendarEntry): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/calendar"
        return try {
            val uid = requireUserId()
            val cleanTopic = entry.topicTitle.trim().ifBlank { "Untitled Video Idea" }.take(160)
            val cleanDate = entry.scheduledDate.trim().ifBlank { "2026-12-08" }.take(16)
            val cleanCategory = entry.category.trim().ifBlank { "Education" }.take(40)
            val cleanLang = entry.language.trim().ifBlank { "English" }.take(30)
            val cleanFormat = ContentFormat.fromRaw(entry.format).name
            val cleanStatus = ProjectStatus.fromRaw(entry.status).name
            val cleanDay = entry.dayNumber.coerceIn(1L, 31L)

            val docRef = if (entry.id.isBlank()) {
                db.collection("users").document(uid).collection("calendar").document()
            } else {
                db.collection("users").document(uid).collection("calendar").document(entry.id)
            }
            docPath = docRef.path

            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "dayNumber" to cleanDay,
                "scheduledDate" to cleanDate,
                "topicTitle" to cleanTopic,
                "category" to cleanCategory,
                "format" to cleanFormat,
                "language" to cleanLang,
                "notes" to entry.notes?.trim()?.takeIf { it.isNotEmpty() }?.take(4000),
                "status" to cleanStatus,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateCalendarStatus(entryId: String, status: ProjectStatus): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/calendar/$entryId"
        return try {
            val uid = requireUserId()
            require(entryId.isNotBlank()) { "Calendar entry ID must not be blank." }
            val docRef = db.collection("users").document(uid).collection("calendar").document(entryId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "status" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCalendarEntry(entryId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/calendar/$entryId"
        return try {
            val uid = requireUserId()
            require(entryId.isNotBlank()) { "Calendar entry ID must not be blank." }
            val docRef = db.collection("users").document(uid).collection("calendar").document(entryId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
