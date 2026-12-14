package app.stillwater.data.repo

import app.stillwater.data.TimeProvider
import app.stillwater.data.db.FocusGroup
import app.stillwater.data.db.FocusGroupDao
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

@Singleton
class FocusGroupRepository @Inject constructor(private val dao: FocusGroupDao, private val time: TimeProvider) {
    val groups: Flow<List<FocusGroup>> = dao.observeAll()
    suspend fun get(id: String): FocusGroup? = dao.byId(id)

    suspend fun save(id: String?, name: String, emoji: String, packages: List<String>): FocusGroup {
        val existing = id?.let { dao.byId(it) }
        val g = FocusGroup(
            id = existing?.id ?: UUID.randomUUID().toString(),
            name = app.stillwater.domain.InputLimits.name(name, "My apps"), emoji = emoji.ifBlank { "phone" },
            packages = packages.distinct(), createdAt = existing?.createdAt ?: time.now(),
        )
        dao.upsert(g)
        return g
    }

    suspend fun delete(id: String) = dao.delete(id)
    suspend fun restore(g: FocusGroup) = dao.upsert(g)
}
