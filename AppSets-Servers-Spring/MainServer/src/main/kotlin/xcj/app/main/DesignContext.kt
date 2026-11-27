package xcj.app.main

import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.springframework.context.ApplicationContext
import org.springframework.context.ApplicationContextAware
import org.springframework.stereotype.Component
import xcj.app.util.PurpleLogger

/**
 * 应用级协程作用域。
 *
 * 旧实现使用 EmptyCoroutineContext + Job，任何未捕获异常都会取消整个作用域，
 * 并且后台任务异常完全静默。这里改为 SupervisorJob + IO + 统一异常日志。
 */
@Component
class DesignContext : ApplicationContextAware {

    companion object {
        private const val TAG = "DesignContext"
    }

    lateinit var appContext: ApplicationContext

    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        PurpleLogger.current.e(TAG, "uncaught coroutine exception:${throwable.message}", throwable)
    }

    val coroutineScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)

    override fun setApplicationContext(applicationContext: ApplicationContext) {
        appContext = applicationContext
    }

}
