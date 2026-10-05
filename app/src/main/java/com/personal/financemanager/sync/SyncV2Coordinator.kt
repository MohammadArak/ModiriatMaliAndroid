package com.personal.financemanager.sync

import android.content.Context
import androidx.room.withTransaction
import com.personal.financemanager.data.FinanceDatabase
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject

/** Manual and periodic WorkManager jobs have different unique names. This lock also
 * serializes conflict resolution. Local edits remain concurrent and are content-checked.
 */
internal object SyncV2Coordinator {
    private val mutex = Mutex()
    /** Automatic profile inference must not run between pages of the same pull. */
    suspend fun <T> withStableProfile(block: suspend () -> T): T = mutex.withLock { block() }
    data class ConflictView(val record: JSONObject, val local: SyncV2Row, val session: String, val dataset: String)

    private class Session(context: Context) {
        val prefs = ServerPreferences(context)
        val config = prefs.snapshot()
        val token = prefs.syncSession(config)
        val db = FinanceDatabase.get(context)
        val rows = SyncV2Rows(db)
        val store = SyncStateStore(db.openHelper.writableDatabase, token)
        val api: SyncV2Api
        lateinit var dataset: String
        val deferred = mutableSetOf<String>()

        init {
            check(config.configured) { "ابتدا سرور را تنظیم کنید." }
            check(config.baseUrl.startsWith("https://", true)) { "آدرس سرور باید HTTPS باشد." }
            api = SyncV2Api(SyncApiClient(config.baseUrl, config.apiKey), prefs.clientId(), token)
        }
        suspend fun start() {
            val remote = api.state()
            dataset = remote.getString("dataset_id")
            db.withTransaction {
                check(prefs.syncSession() == token) { "تنظیمات سرور تغییر کرده است." }
                store.initialize(dataset)
                // Restoring an older server backup can retain its dataset ID but
                // lower its head. Preserve local rows and rebuild revision baselines.
                if ((store.meta("cursor")?.toLong() ?: 0) > remote.getLong("head") ||
                    store.maximumRevision() > remote.getLong("head")) {
                    SyncStateStore.invalidate(db.openHelper.writableDatabase)
                    store.initialize(dataset)
                }
            }
        }

        suspend fun accept(result: JSONObject, sent: SyncV2Row, expectedFingerprint: String = sent.fingerprint) {
            val latest = result.optJSONObject("latest_payload")
            val latestRevision = result.optLong("latest_revision", result.getLong("revision"))
            val acknowledged = SyncV2Row(result.getString("kind"), result.getJSONObject("payload"))
            val remote = if (latest != null && latestRevision > result.getLong("revision"))
                SyncV2Row(result.getString("kind"), latest) else acknowledged
            db.withTransaction {
                store.guard(prefs)
                val current = rows.find(sent)
                if (SyncRevisionPolicy.mayApplyAcknowledgement(current?.fingerprint, expectedFingerprint)) {
                    rows.apply(remote)
                    val applied = rows.find(remote) ?: error("رکورد دریافتی ذخیره نشد")
                    store.save(remote.key, SyncStateStore.Row(latestRevision, applied.fingerprint))
                } else {
                    // A newer local edit remains dirty, even with the same updatedAt.
                    // The acknowledged snapshot is a baseline, never a replacement.
                    store.save(sent.key, SyncStateStore.Row(result.getLong("revision"),
                        if (result.optString("choice") == "server") acknowledged.fingerprint else expectedFingerprint))
                }
            }
        }

        suspend fun recoverResolutions() {
            val blocked = db.withTransaction { store.guard(prefs); store.conflicts() }
            for ((key, id) in blocked) {
                val record = api.conflict(id)
                val result = record.optJSONObject("resolution") ?: continue
                val original = SyncV2Row(record.getString("kind"), record.getJSONObject("local_payload"))
                // Locate by natural identity; the rejected payload may use a canonical ID.
                val current = db.withTransaction { store.guard(prefs); rows.find(original) }
                if (current != null) accept(result, current, result.getString("client_fingerprint"))
                else db.withTransaction {
                    store.guard(prefs)
                    store.save(key, SyncStateStore.Row(result.getLong("revision"), null))
                }
            }
        }

        suspend fun pull() {
            db.withTransaction { store.guard(prefs); store.setMeta("profile_pull_complete", "false") }
            repeat(100) {
                val cursor = db.withTransaction { store.guard(prefs); store.meta("cursor")?.toLong() ?: 0L }
                val response = api.pull(dataset, cursor)
                check(response.getString("dataset_id") == dataset)
                val entries = response.getJSONArray("entries")
                db.withTransaction {
                    store.guard(prefs)
                    for (index in 0 until entries.length()) {
                        val entry = entries.getJSONObject(index)
                        val remote = SyncV2Row(entry.getString("kind"), entry.getJSONObject("payload"))
                        val current = rows.find(remote)
                        val meta = store.row(remote.key)
                        if (entry.getLong("revision") > meta.revision &&
                            SyncRevisionPolicy.mayApplyRemote(current?.fingerprint, meta.ack, meta.conflict)) {
                            rows.apply(remote)
                            val applied = rows.find(remote) ?: error("رکورد دریافتی ذخیره نشد")
                            store.save(remote.key, SyncStateStore.Row(entry.getLong("revision"), applied.fingerprint))
                        }
                    }
                    val next = response.getLong("next_cursor")
                    check(next >= cursor && (!response.getBoolean("has_more") || next > cursor))
                    store.setMeta("cursor", next.toString())
                    if (!response.getBoolean("has_more")) store.setMeta("profile_pull_complete", "true")
                }
                if (!response.getBoolean("has_more")) return
            }
            error("دریافت اطلاعات هنوز کامل نشده؛ همگام‌سازی دوباره اجرا می‌شود.")
        }

        suspend fun push() {
            repeat(100) {
                val batch = db.withTransaction {
                    store.guard(prefs)
                    val dirty = rows.all().map { it to store.row(it.key) }.filter { (row, meta) ->
                        meta.conflict == null && row.key !in deferred && SyncRevisionPolicy.isDirty(row.fingerprint, meta.ack)
                    }
                    // One kind per batch keeps goal parents ahead of child movements.
                    dirty.firstOrNull()?.let { first -> dirty.filter { it.first.kind == first.first.kind }.take(100) } ?: emptyList()
                }
                if (batch.isEmpty()) return
                val response = api.push(dataset, batch)
                check(response.getString("dataset_id") == dataset)
                val outcomes = response.getJSONArray("outcomes")
                check(outcomes.length() == batch.size) { "پاسخ سرور برای همهٔ رکوردها موجود نیست." }
                for (index in batch.indices) {
                    val sent = batch[index].first
                    val result = outcomes.getJSONObject(index)
                    check(result.getString("kind") == sent.kind && result.getString("input_id") == sent.id)
                    when (result.getString("status")) {
                        "applied", "unchanged" -> accept(result, sent)
                        "conflict" -> db.withTransaction {
                            store.guard(prefs)
                            val meta = store.row(sent.key)
                            store.save(sent.key, meta.copy(conflict = result.getString("conflict_id")))
                        }
                        "deferred" -> {
                            check(result.optString("reason") == "GOAL_UNAVAILABLE")
                            deferred.add(sent.key)
                        }
                        else -> error("نتیجهٔ همگام‌سازی رکورد مشخص نیست.")
                    }
                }
            }
            error("ارسال اطلاعات هنوز کامل نشده؛ همگام‌سازی دوباره اجرا می‌شود.")
        }
    }

    suspend fun sync(context: Context): Int = mutex.withLock {
        val session = Session(context)
        session.start()
        session.recoverResolutions()
        session.pull()
        session.push()
        session.pull()
        session.db.withTransaction {
            session.store.guard(session.prefs)
            val count = session.store.conflicts().size
            session.prefs.markSuccess()
            val messages = buildList {
                if (count > 0) add("$count تعارض ذخیره شده؛ بخش بررسی تعارض‌ها را باز کنید.")
                if (session.deferred.isNotEmpty()) add("${session.deferred.size} جابه‌جایی هنوز ارسال نشده؛ وضعیت هدف مالی مرتبط را بررسی کنید.")
            }
            if (messages.isNotEmpty()) session.prefs.markError(messages.joinToString(" "))
            count
        }
    }

    suspend fun conflicts(context: Context): List<ConflictView> = mutex.withLock {
        val session = Session(context)
        session.start()
        session.recoverResolutions()
        val result = mutableListOf<ConflictView>()
        var after = ""
        repeat(100) {
            val page = session.api.conflicts(after).getJSONArray("conflicts")
            for (index in 0 until page.length()) {
                val record = page.getJSONObject(index)
                val original = SyncV2Row(record.getString("kind"), record.getJSONObject("local_payload"))
                val current = session.db.withTransaction { session.store.guard(session.prefs); session.rows.find(original) }
                if (current != null) result.add(ConflictView(record, current, session.token, session.dataset))
            }
            if (page.length() < 100) return@withLock result
            after = page.getJSONObject(page.length() - 1).getString("id")
        }
        error("تعداد تعارض‌ها زیاد است؛ دوباره بارگذاری کنید.")
    }

    suspend fun resolve(context: Context, view: ConflictView, choice: String) = mutex.withLock {
        val session = Session(context)
        session.start()
        check(session.token == view.session && session.dataset == view.dataset) {
            "سرور یا تنظیمات تغییر کرده؛ نسخه‌ها را دوباره بارگذاری کنید."
        }
        session.db.withTransaction {
            session.store.guard(session.prefs)
            check(session.rows.find(view.local)?.fingerprint == view.local.fingerprint) {
                "نسخهٔ دستگاه تغییر کرده؛ نسخه‌های جدید را دوباره بررسی کنید."
            }
        }
        val result = session.api.resolve(session.dataset, view.record, choice, view.local)
        session.accept(result, view.local)
        session.db.withTransaction {
            session.store.guard(session.prefs)
            val remaining = session.store.conflicts().size
            session.prefs.markSuccess()
            if (remaining > 0) session.prefs.markError("$remaining تعارض باقی مانده؛ بخش بررسی تعارض‌ها را باز کنید.")
        }
    }

    fun errorMessage(error: Exception): String = when {
        error is SyncHttpException && error.status == 404 -> "سرور از همگام‌سازی جدید پشتیبانی نمی‌کند؛ سرور را ارتقا دهید."
        error is SyncHttpException && error.isCode("CONFLICT_CHANGED") -> "نسخهٔ سرور تغییر کرده؛ نسخه‌های جدید را دوباره بررسی کنید."
        error is SyncHttpException && error.isCode("GOAL_UNAVAILABLE") -> "هدف مالی مرتبط حذف شده یا موجود نیست؛ ابتدا وضعیت هدف را بررسی کنید."
        error is SyncHttpException -> "همگام‌سازی انجام نشد (HTTP ${error.status})."
        else -> error.message ?: "همگام‌سازی انجام نشد."
    }
}
