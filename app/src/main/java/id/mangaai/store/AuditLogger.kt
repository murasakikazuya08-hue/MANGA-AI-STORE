package id.mangaai.store

import android.content.Context
import id.mangaai.store.data.AuditLogEntity
import id.mangaai.store.data.StoreDatabase

object AuditLogger {
    suspend fun record(context: Context, module: String, entityId: String = "", action: String, summary: String) {
        StoreDatabase.getInstance(context).auditLogDao().insert(
            AuditLogEntity(entityType = module, entityId = entityId, action = action, summary = summary)
        )
    }
}
