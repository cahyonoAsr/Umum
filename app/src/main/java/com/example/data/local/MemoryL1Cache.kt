package com.example.data.local

import com.example.data.ApprovalSignature
import com.example.data.EmergencyContact
import com.example.data.FireAlarmFloor
import com.example.data.OperationalUnit
import com.example.data.PocketBookSection
import com.example.data.SecurityArchive
import com.example.data.UserAccessProfile
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * LAPIS 1 — Memori Cepat L1 (RAM Hot Cache).
 * Stores parsed, ready-to-render immutable collections in memory for sub-millisecond reads
 * across tab switches, recompositions, and screen transitions without hitting SQLite or Cloud.
 */
object MemoryL1Cache {

    private val accessProfiles = ConcurrentHashMap<String, UserAccessProfile>()
    private val pocketBookByScope = ConcurrentHashMap<String, List<PocketBookSection>>()
    private val operationalUnitsByScope = ConcurrentHashMap<String, List<OperationalUnit>>()
    private val fireAlarmFloors = ConcurrentHashMap<String, List<FireAlarmFloor>>()
    private val approvalSignatures = ConcurrentHashMap<String, List<ApprovalSignature>>()
    private val securityArchives = ConcurrentHashMap<String, List<SecurityArchive>>()
    private val emergencyContacts = ConcurrentHashMap<String, List<EmergencyContact>>()

    private val cacheHits = AtomicLong(0L)
    private val cacheWrites = AtomicLong(0L)

    fun getAccessProfile(key: String): UserAccessProfile? =
        accessProfiles[key]?.also { cacheHits.incrementAndGet() }

    fun putAccessProfile(key: String, profile: UserAccessProfile) {
        accessProfiles[key] = profile
        cacheWrites.incrementAndGet()
    }

    fun getPocketBook(scopeKey: String): List<PocketBookSection>? =
        pocketBookByScope[scopeKey]?.also { cacheHits.incrementAndGet() }

    fun putPocketBook(scopeKey: String, items: List<PocketBookSection>) {
        pocketBookByScope[scopeKey] = items
        cacheWrites.incrementAndGet()
    }

    fun getOperationalUnits(scopeKey: String): List<OperationalUnit>? =
        operationalUnitsByScope[scopeKey]?.also { cacheHits.incrementAndGet() }

    fun putOperationalUnits(scopeKey: String, items: List<OperationalUnit>) {
        operationalUnitsByScope[scopeKey] = items
        cacheWrites.incrementAndGet()
    }

    fun getFireAlarmFloors(key: String): List<FireAlarmFloor>? =
        fireAlarmFloors[key]?.also { cacheHits.incrementAndGet() }

    fun putFireAlarmFloors(key: String, items: List<FireAlarmFloor>) {
        fireAlarmFloors[key] = items
        cacheWrites.incrementAndGet()
    }

    fun getApprovalSignatures(key: String): List<ApprovalSignature>? =
        approvalSignatures[key]?.also { cacheHits.incrementAndGet() }

    fun putApprovalSignatures(key: String, items: List<ApprovalSignature>) {
        approvalSignatures[key] = items
        cacheWrites.incrementAndGet()
    }

    fun getSecurityArchives(key: String): List<SecurityArchive>? =
        securityArchives[key]?.also { cacheHits.incrementAndGet() }

    fun putSecurityArchives(key: String, items: List<SecurityArchive>) {
        securityArchives[key] = items
        cacheWrites.incrementAndGet()
    }

    fun getEmergencyContacts(key: String): List<EmergencyContact>? =
        emergencyContacts[key]?.also { cacheHits.incrementAndGet() }

    fun putEmergencyContacts(key: String, items: List<EmergencyContact>) {
        emergencyContacts[key] = items
        cacheWrites.incrementAndGet()
    }

    fun totalCachedEntries(): Int {
        return accessProfiles.size +
            pocketBookByScope.values.sumOf { it.size } +
            operationalUnitsByScope.values.sumOf { it.size } +
            fireAlarmFloors.values.sumOf { it.size } +
            approvalSignatures.values.sumOf { it.size } +
            securityArchives.values.sumOf { it.size } +
            emergencyContacts.values.sumOf { it.size }
    }

    fun hitCount(): Long = cacheHits.get()

    fun writeCount(): Long = cacheWrites.get()

    /**
     * Releases RAM cache cleanly (e.g., on user sign-out, account switch, or low-memory trim).
     */
    fun clearAll() {
        accessProfiles.clear()
        pocketBookByScope.clear()
        operationalUnitsByScope.clear()
        fireAlarmFloors.clear()
        approvalSignatures.clear()
        securityArchives.clear()
        emergencyContacts.clear()
    }
}
