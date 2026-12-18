package n7.fidgetwidgets.advent

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.os.PersistableBundle
import kotlin.concurrent.thread

/** Runs [DocSim] as a job (debug only): up to ten minutes, the app is not frozen meanwhile, no ANR. */
class DocSimJob : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        val part = params.extras.getString("part")
        thread(name = "docsim") { try { if (part == null || part == "still") StillRace.run(applicationContext); if (part != "still") DocSim.runAll(applicationContext, part) } finally { jobFinished(params, false) } }
        return true
    }

    override fun onStopJob(params: JobParameters) = false

    companion object {
        fun start(context: Context, part: String?) {
            val job = JobInfo.Builder(6767, ComponentName(context, DocSimJob::class.java))
                .setOverrideDeadline(0)
                .setExtras(PersistableBundle().apply { if (part != null) putString("part", part) })
                .build()
            context.getSystemService(JobScheduler::class.java).schedule(job)
        }
    }
}
