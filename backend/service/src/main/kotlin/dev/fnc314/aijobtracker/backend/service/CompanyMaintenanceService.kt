package dev.fnc314.aijobtracker.backend.service

import com.google.cloud.Timestamp
import com.google.cloud.firestore.DocumentSnapshot
import com.google.cloud.firestore.Firestore
import com.google.cloud.firestore.SetOptions
import dev.fnc314.aijobtracker.backend.BackendBootstrap
import dev.fnc314.aijobtracker.records.parser.DocumentIdGenerator
import java.time.Instant

/**
 * Handles company deduplication, orphan audits, and zero-application migrations.
 */
internal object CompanyMaintenanceService {
  /** Merges duplicate Firestore company documents into canonical slugs and reconciles application references. */
  internal fun deduplicateCompanies(dryRun: Boolean): Map<String, Any> {
    val db = BackendBootstrap.remoteDatabase
    val companiesSnapshot = db.collection("companies").get().get()
    val appsSnapshot = db.collection("applications").get().get()

    val entries = companiesSnapshot.documents.map(::toCompanyEntry)
    val grouped = entries.groupBy { it.canonicalId }
    val mergedGroups = mutableListOf<String>()
    val deletedIds = mutableListOf<String>()

    for ((canonicalId, group) in grouped) {
      if (group.size > 1 || group.any { it.docId != canonicalId }) {
        mergeCompanyGroup(db, canonicalId, group, dryRun, mergedGroups, deletedIds)
      }
    }

    val appSync = reconcileApplicationsForDedup(db, appsSnapshot.documents, dryRun)
    if (!dryRun && (deletedIds.isNotEmpty() || appSync.updatedCount > 0 || appSync.renamed.isNotEmpty())) {
      CompanyMetricsService.recalculateCompanyMetrics(null)
    }

    return mapOf(
      "status" to "SUCCESS",
      "dryRun" to dryRun,
      "mergedGroupsCount" to mergedGroups.size,
      "mergedGroups" to mergedGroups,
      "deletedCompanyIdsCount" to deletedIds.size,
      "deletedCompanyIds" to deletedIds,
      "applicationsUpdated" to appSync.updatedCount,
      "applicationsRenamedCount" to appSync.renamed.size,
      "applicationsRenamed" to appSync.renamed,
      "timestamp" to Timestamp.now().toString(),
    )
  }

  private fun toCompanyEntry(doc: DocumentSnapshot): CompanyEntry {
    val data: Map<String, Any?> = doc.data.orEmpty()
    val name = (data["name"] as? String)?.takeIf { it.isNotBlank() }
      ?: (data["company"] as? String)?.takeIf { it.isNotBlank() }
      ?: doc.id
    val byName = DocumentIdGenerator.slug(name)
    val byId = DocumentIdGenerator.slug(doc.id)
    val canonicalId = byName.ifEmpty { byId.ifEmpty { doc.id } }
    return CompanyEntry(docId = doc.id, data = data, canonicalId = canonicalId)
  }

  private fun mergeCompanyGroup(
    db: Firestore,
    canonicalId: String,
    group: List<CompanyEntry>,
    dryRun: Boolean,
    mergedGroups: MutableList<String>,
    deletedIds: MutableList<String>,
  ) {
    val canonicalEntry = group.find { it.docId == canonicalId }
    val mergedData = mutableMapOf<String, Any?>()
    val ordered = group.sortedBy {
      if (it.docId == canonicalId) {
        1
      } else {
        0
      }
    }
    val collectedAliases = linkedSetOf<String>()

    for (entry in ordered) {
      mergeEntryFields(entry, canonicalId, mergedData, collectedAliases)
    }

    val canonicalName = (canonicalEntry?.data?.get("name") as? String)?.takeIf { it.isNotBlank() }
      ?: (mergedData["name"] as? String)?.takeIf { it.isNotBlank() }
      ?: canonicalId
    collectedAliases.remove(canonicalName)
    collectedAliases.remove(canonicalId)

    mergedData["companyId"] = canonicalId
    mergedData["name"] = canonicalName
    if (collectedAliases.isNotEmpty()) {
      mergedData["aliases"] = collectedAliases.toList()
    }
    mergedData["updatedAt"] = Timestamp.now()

    val duplicateDocIds = group.map { it.docId }.filter { it != canonicalId }
    mergedGroups.add("$canonicalId <- ${duplicateDocIds.ifEmpty { listOf(canonicalId) }}")

    if (!dryRun) {
      val filteredPayload = mergedData.mapNotNull { (key, value) -> value?.let { key to it } }.toMap()
      db.collection("companies").document(canonicalId).set(filteredPayload, SetOptions.merge()).get()
      for (dupId in duplicateDocIds) {
        db.collection("companies").document(dupId).delete().get()
        deletedIds.add(dupId)
      }
    } else {
      deletedIds.addAll(duplicateDocIds)
    }
  }

  private fun mergeEntryFields(
    entry: CompanyEntry,
    canonicalId: String,
    mergedData: MutableMap<String, Any?>,
    collectedAliases: MutableSet<String>,
  ) {
    for ((k, v) in entry.data) {
      if (v != null && (v !is String || v.isNotBlank())) {
        mergedData[k] = v
      }
    }
    val entryAliases = (entry.data["aliases"] as? List<*>)
      ?.mapNotNull { it?.toString()?.trim()?.takeIf { s -> s.isNotEmpty() } }
      .orEmpty()
    collectedAliases.addAll(entryAliases)
    (entry.data["name"] as? String)?.trim()?.takeIf { it.isNotBlank() }?.let(collectedAliases::add)
    if (entry.docId != canonicalId) {
      collectedAliases.add(entry.docId)
    }
  }

  private fun reconcileApplicationsForDedup(
    db: Firestore,
    appDocs: List<DocumentSnapshot>,
    dryRun: Boolean,
  ): ApplicationSyncResult {
    var applicationsUpdated = 0
    val renamedApplications = mutableListOf<String>()

    for (appDoc in appDocs) {
      val existingCompanyId = appDoc.getString("companyId")?.trim().orEmpty()
      val companyName = appDoc.getString("company")?.trim().orEmpty()
      val role = appDoc.getString("role")?.trim().orEmpty()
      val expectedCompanyId = when {
        companyName.isNotEmpty() -> DocumentIdGenerator.slug(companyName)
        existingCompanyId.isNotEmpty() -> DocumentIdGenerator.slug(existingCompanyId)
        else -> ""
      }
      val needsCompanyIdUpdate = expectedCompanyId.isNotEmpty() && existingCompanyId != expectedCompanyId
      val expectedDocId = if (role.isNotEmpty()) {
        DocumentIdGenerator.documentId(
          companyName,
          role,
        )
      } else {
        expectedCompanyId
      }
      val needsDocIdRename = appDoc.id != expectedDocId && expectedDocId.isNotEmpty()

      if (needsCompanyIdUpdate) {
        applicationsUpdated++
      }
      if (needsDocIdRename) {
        renamedApplications.add("${appDoc.id} -> $expectedDocId")
        if (!dryRun) {
          renameApplicationDocument(db, appDoc, expectedDocId, expectedCompanyId)
        }
      } else if (needsCompanyIdUpdate && !dryRun) {
        appDoc.reference.set(
          mapOf("companyId" to expectedCompanyId, "updatedAt" to Timestamp.now()),
          SetOptions.merge(),
        ).get()
      }
    }
    return ApplicationSyncResult(updatedCount = applicationsUpdated, renamed = renamedApplications)
  }

  private fun renameApplicationDocument(
    db: Firestore,
    sourceDoc: DocumentSnapshot,
    targetDocId: String,
    canonicalCompanyId: String,
  ) {
    val sourceRef = sourceDoc.reference
    val targetRef = db.collection("applications").document(targetDocId)
    val sourceData = (sourceDoc.data ?: emptyMap<String, Any?>()).toMutableMap()
    sourceData["companyId"] = canonicalCompanyId
    sourceData["id"] = targetDocId
    sourceData["updatedAt"] = Timestamp.now()

    val subcollectionsData = listOf("events", "artifacts").mapNotNull { collName ->
      val subdocs = sourceRef.collection(collName).get().get().documents.map { it.id to it.data }
      if (subdocs.isNotEmpty()) {
        collName to subdocs
      } else {
        null
      }
    }.toMap()

    val batch = db.batch()
    batch.set(targetRef, sourceData)
    subcollectionsData.forEach { (collName, subdocs) ->
      subdocs.forEach { (subdocId, subdocData) ->
        batch.set(targetRef.collection(collName).document(subdocId), subdocData)
      }
    }
    batch.commit()

    val emailsSnapshot = db.collection("emails").whereEqualTo("applicationId", sourceDoc.id).get().get()
    if (!emailsSnapshot.documents.isEmpty()) {
      val emailBatch = db.batch()
      for (emailDoc in emailsSnapshot.documents) {
        emailBatch.set(
          emailDoc.reference,
          mapOf("applicationId" to targetDocId, "updatedAt" to Instant.now().toString()),
          SetOptions.merge(),
        )
      }
      emailBatch.commit()
    }

    val deleteBatch = db.batch()
    subcollectionsData.forEach { (collName, subdocs) ->
      subdocs.forEach { (subdocId, _) ->
        deleteBatch.delete(sourceRef.collection(collName).document(subdocId))
      }
    }
    deleteBatch.delete(sourceRef)
    deleteBatch.commit()
    println("Migrated application: ${sourceDoc.id} -> $targetDocId")
  }

  /** Audits zero-application company records for garbage entries and optionally deletes them. */
  internal fun auditOrphanCompanies(dryRun: Boolean): Map<String, Any> {
    val db = BackendBootstrap.remoteDatabase
    val snapshot = db.collection("companies").get().get()
    val state = AuditState()

    for (doc in snapshot.documents) {
      classifyAuditCompany(doc, state)
    }

    val deletedIds = if (!dryRun) {
      state.garbage.map { entry ->
        db.collection("companies").document(entry.docId).delete().get()
        entry.docId
      }
    } else {
      emptyList()
    }

    return buildAuditReport(state, deletedIds, dryRun)
  }

  private fun classifyAuditCompany(doc: DocumentSnapshot, state: AuditState) {
    val data: Map<String, Any?> = doc.data.orEmpty()
    val docId = doc.id
    val name = (data["name"] as? String)?.takeIf { it.isNotBlank() } ?: docId
    val enriched = isCompanyEnriched(data)
    val appsTotal = extractAppsTotal(data)

    val entry = AuditEntry(docId = docId, name = name, enriched = enriched, appsTotal = appsTotal, garbageReason = null)
    state.allCompanies.add(entry)
    if (appsTotal == 0) {
      state.zeroAppCompanies.add(entry)
      if (enriched) {
        state.enrichedZeroApp.add(entry)
      }
    }
    if (enriched || appsTotal != 0) {
      return
    }

    if (docId in CompanyGarbageClassifier.keepList) {
      state.orphans.add(entry)
      state.flagged.add(entry)
      return
    }

    val reason = CompanyGarbageClassifier.classifyGarbageReason(
      docId = docId,
      name = name,
      corporateSuffixes = CompanyGarbageClassifier.auditCorporateSuffixes,
    )
    if (reason != null) {
      val updated = entry.copy(garbageReason = reason)
      state.orphans.add(updated)
      state.garbage.add(updated)
    } else {
      state.orphans.add(entry)
      state.flagged.add(entry)
    }
  }

  private fun buildAuditReport(
    state: AuditState,
    deletedIds: List<String>,
    dryRun: Boolean,
  ): Map<String, Any> {
    val result = mutableMapOf<String, Any>(
      "totalCompanies" to state.allCompanies.size,
      "zeroAppCompanies" to state.zeroAppCompanies.size,
      "enrichedZeroApp" to state.enrichedZeroApp.size,
      "orphans" to state.orphans.size,
      "garbage" to state.garbage.size,
      "flagged" to state.flagged.size,
      "deleted" to deletedIds.size,
      "dryRun" to dryRun,
    )
    if (state.garbage.isNotEmpty()) {
      result["garbageList"] = state.garbage.map {
        mapOf(
          "id" to it.docId,
          "name" to it.name,
          "reason" to it.garbageReason,
        )
      }
    }
    if (state.flagged.isNotEmpty()) {
      result["flaggedList"] = state.flagged.map { mapOf("id" to it.docId, "name" to it.name) }
    }
    if (state.enrichedZeroApp.isNotEmpty()) {
      result["enrichedZeroAppList"] = state.enrichedZeroApp.map { mapOf("id" to it.docId, "name" to it.name) }
    }
    if (state.zeroAppCompanies.isNotEmpty()) {
      result["zeroAppList"] = state.zeroAppCompanies.map {
        mapOf(
          "id" to it.docId,
          "name" to it.name,
          "enriched" to it.enriched,
        )
      }
    }
    if (!dryRun && deletedIds.isNotEmpty()) {
      result["deletedIds"] = deletedIds
    }
    return result
  }

  /** Deletes garbage zero-application companies and migrates remaining prospects to `potentials`. */
  internal fun migrateZeroAppToPotentials(dryRun: Boolean): Map<String, Any> {
    val db = BackendBootstrap.remoteDatabase
    val snapshot = db.collection("companies").get().get()
    val state = MigrationState()

    for (doc in snapshot.documents) {
      classifyMigrationCompany(doc, state)
    }

    val finalMigrate = collapseDuplicatePotentials(state.toMigrate)
    val deletedIds = mutableListOf<String>()
    val migratedIds = mutableListOf<String>()
    if (!dryRun) {
      executePotentialsMigration(db, state.toDelete, finalMigrate, deletedIds, migratedIds)
    }

    return buildMigrationReport(state, finalMigrate, deletedIds, migratedIds, dryRun)
  }

  private fun classifyMigrationCompany(doc: DocumentSnapshot, state: MigrationState) {
    val data: Map<String, Any?> = doc.data.orEmpty()
    if (extractAppsTotal(data) > 0) {
      return
    }

    val docId = doc.id
    val name = (data["name"] as? String)?.takeIf { it.isNotBlank() } ?: docId
    val entry = MigrateEntry(docId, name, data, null)

    when {
      docId in CompanyGarbageClassifier.keepList -> {
        state.toKeep.add(entry)
      }

      docId in CompanyGarbageClassifier.approvedDeleteIds -> {
        state.toDelete.add(
          entry.copy(garbageReason = "Approved for deletion"),
        )
      }

      else -> {
        val reason = CompanyGarbageClassifier.classifyGarbageReason(
          docId = docId,
          name = name,
          corporateSuffixes = CompanyGarbageClassifier.migrationCorporateSuffixes,
        )
        if (reason != null) {
          state.toDelete.add(entry.copy(garbageReason = reason))
        } else {
          state.toMigrate.add(entry)
        }
      }
    }
  }

  private fun collapseDuplicatePotentials(entries: List<MigrateEntry>): List<MigrateEntry> {
    val collapsed = mutableMapOf<String, MigrateEntry>()
    for (entry in entries) {
      val baseName = entry.name.lowercase().trim()
      val isDuplicate = collapsed.values.any { existing ->
        val existingName = existing.name.lowercase().trim()
        existingName == baseName || existingName.startsWith(baseName) || baseName.startsWith(existingName)
      }
      if (!isDuplicate) {
        collapsed[entry.docId] = entry
      }
    }
    return collapsed.values.toList()
  }

  private fun executePotentialsMigration(
    db: Firestore,
    toDelete: List<MigrateEntry>,
    finalMigrate: List<MigrateEntry>,
    deletedIds: MutableList<String>,
    migratedIds: MutableList<String>,
  ) {
    for (g in toDelete) {
      db.collection("companies").document(g.docId).delete().get()
      deletedIds.add(g.docId)
    }
    for (entry in finalMigrate) {
      val potentialData = entry.data.toMutableMap()
      potentialData["sourceCompanyId"] = entry.docId
      potentialData["migratedAt"] = Timestamp.now()
      db.collection("potentials").document(entry.docId).set(potentialData).get()
      db.collection("companies").document(entry.docId).delete().get()
      migratedIds.add(entry.docId)
    }
  }

  private fun buildMigrationReport(
    state: MigrationState,
    finalMigrate: List<MigrateEntry>,
    deletedIds: List<String>,
    migratedIds: List<String>,
    dryRun: Boolean,
  ): Map<String, Any> {
    val result = mutableMapOf<String, Any>(
      "totalZeroApp" to (state.toDelete.size + finalMigrate.size + state.toKeep.size),
      "deleted" to deletedIds.size,
      "migrated" to migratedIds.size,
      "kept" to state.toKeep.size,
      "dryRun" to dryRun,
    )
    if (state.toDelete.isNotEmpty()) {
      result["deleteList"] = state.toDelete.map {
        mapOf(
          "id" to it.docId,
          "name" to it.name,
          "reason" to it.garbageReason,
        )
      }
    }
    if (finalMigrate.isNotEmpty()) {
      result["migrateList"] = finalMigrate.map { mapOf("id" to it.docId, "name" to it.name) }
    }
    if (state.toKeep.isNotEmpty()) {
      result["keepList"] = state.toKeep.map { mapOf("id" to it.docId, "name" to it.name) }
    }
    if (!dryRun) {
      result["deletedIds"] = deletedIds
      result["migratedIds"] = migratedIds
    }
    return result
  }

  private fun isCompanyEnriched(data: Map<String, Any?>): Boolean {
    val hasSector = !(data["sector"] as? String).isNullOrBlank()
    val hasLinkedinUrl = !(data["linkedinUrl"] as? String).isNullOrBlank()
    val hasWebsite = !(data["website"] as? String).isNullOrBlank()
    val hasDescription = !(data["description"] as? String).isNullOrBlank()
    val hasHunterIoId = !(data["hunterIoId"] as? String).isNullOrBlank()
    return hasSector || hasLinkedinUrl || hasWebsite || hasDescription || hasHunterIoId
  }

  private fun extractAppsTotal(data: Map<String, Any?>): Int {
    val metrics = data["metrics"] as? Map<*, *>
    val counts = metrics?.get("counts") as? Map<*, *>
    return (counts?.get("total") as? Number)?.toInt() ?: 0
  }

  /** Existing company document paired with its normalized canonical identifier. */
  private data class CompanyEntry(
    /** Existing Firestore document ID under `companies`. */
    internal val docId: String,
    /** Raw Firestore document fields. */
    internal val data: Map<String, Any?>,
    /** Normalized canonical slug computed from company name or document ID. */
    internal val canonicalId: String,
  )

  /** Summary of application documents updated during company ID normalization. */
  private data class ApplicationSyncResult(
    /** Number of applications whose `companyId` needed normalization. */
    internal val updatedCount: Int,
    /** Summary strings (`<oldId> -> <newId>`) of renamed application documents. */
    internal val renamed: List<String>,
  )

  /** Snapshot of a company document evaluated during orphan and garbage auditing. */
  private data class AuditEntry(
    /** Firestore company document identifier. */
    internal val docId: String,
    /** Display name of the company document. */
    internal val name: String,
    /** Whether the company has enrichment metadata populated. */
    internal val enriched: Boolean,
    /** Total applications recorded in company metrics. */
    internal val appsTotal: Int,
    /** Garbage classification reason, or `null` if not classified as garbage. */
    internal val garbageReason: String?,
  )

  /** Company document staged for migration to `potentials` or garbage deletion. */
  private data class MigrateEntry(
    /** Firestore company document identifier. */
    internal val docId: String,
    /** Display name of the company document. */
    internal val name: String,
    /** Raw Firestore document fields copied when migrating to `potentials`. */
    internal val data: Map<String, Any?>,
    /** Garbage reason if scheduled for deletion, or `null` otherwise. */
    internal val garbageReason: String?,
  )

  private class AuditState {
    /** All company documents scanned during the audit. */
    internal val allCompanies: MutableList<AuditEntry> = mutableListOf()

    /** Unenriched zero-application companies identified as orphans. */
    internal val orphans: MutableList<AuditEntry> = mutableListOf()

    /** Orphan companies classified as garbage for deletion. */
    internal val garbage: MutableList<AuditEntry> = mutableListOf()

    /** Orphan companies flagged for manual review rather than deletion. */
    internal val flagged: MutableList<AuditEntry> = mutableListOf()

    /** All companies with zero recorded applications. */
    internal val zeroAppCompanies: MutableList<AuditEntry> = mutableListOf()

    /** Enriched companies that currently have zero recorded applications. */
    internal val enrichedZeroApp: MutableList<AuditEntry> = mutableListOf()
  }

  private class MigrationState {
    /** Zero-application companies classified for permanent deletion. */
    internal val toDelete: MutableList<MigrateEntry> = mutableListOf()

    /** Zero-application companies eligible to migrate to `potentials`. */
    internal val toMigrate: MutableList<MigrateEntry> = mutableListOf()

    /** Zero-application companies explicitly preserved on the keep list. */
    internal val toKeep: MutableList<MigrateEntry> = mutableListOf()
  }
}
