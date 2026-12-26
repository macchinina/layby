package app.layby

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters

/** Twice a day (see [Premium.schedule]): until when this phone is Premium, the current offers, and the end reminders. */
class PremiumWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {
    override fun doWork(): Result {
        val app = applicationContext
        try { L10n.init(app) } catch (_: Exception) {}
        Premium.refreshNow(app)
        try { Premium.remind(app) } catch (_: Exception) {}
        return Result.success()
    }
}
