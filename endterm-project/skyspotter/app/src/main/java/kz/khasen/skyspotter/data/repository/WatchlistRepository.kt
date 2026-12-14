package kz.khasen.skyspotter.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kz.khasen.skyspotter.data.local.WatchItemEntity
import kz.khasen.skyspotter.data.local.WatchlistDao
import kz.khasen.skyspotter.data.local.toDomain
import kz.khasen.skyspotter.model.WatchField
import kz.khasen.skyspotter.model.WatchItem

class WatchlistRepository(private val dao: WatchlistDao) {

    fun items(ownerUid: String): Flow<List<WatchItem>> = dao.observeForOwner(ownerUid).map { l -> l.map { it.toDomain() } }

    suspend fun notifiable(ownerUid: String): List<WatchItem> = dao.notifiableForOwner(ownerUid).map { it.toDomain() }

    suspend fun add(ownerUid: String, pattern: String, label: String, field: WatchField): Long =
        dao.insert(WatchItemEntity(pattern = pattern.trim().uppercase(), label = label.trim(), matchField = field.name, ownerUid = ownerUid, createdAt = System.currentTimeMillis()))

    suspend fun update(id: Long, pattern: String, label: String, field: WatchField, notify: Boolean): Boolean {
        val existing = dao.getById(id) ?: return false
        dao.update(existing.copy(pattern = pattern.trim().uppercase(), label = label.trim(), matchField = field.name, notify = notify))
        return true
    }

    suspend fun setNotify(id: Long, notify: Boolean): Boolean {
        val existing = dao.getById(id) ?: return false
        dao.update(existing.copy(notify = notify))
        return true
    }

    suspend fun markMatched(id: Long, at: Long) = dao.markMatched(id, at)

    suspend fun delete(id: Long) = dao.delete(id)
}
