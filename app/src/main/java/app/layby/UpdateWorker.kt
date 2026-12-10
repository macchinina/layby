package app.layby

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters

/** The background update check (see [Updates.schedule]): asks GitHub, and notifies once per new version. */
class UpdateWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {
    override fun doWork(): Result {
        val app = applicationContext
        if (Updates.fetch(app) != null) Updates.notifyFromBackground(app)
        return Result.success() // a failed check simply waits for the next one
    }
}
