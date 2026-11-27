package xcj.app.main.util

/**
 * 内容检查链。
 *
 * 旧实现把当前索引 [mIndex] 保存在单例对象上，多个请求并发调用时会互相覆盖索引，
 * 甚至重复/跳过一个检查器。这里改为无状态的链式递归调用。
 */
class RealContentCheckChain : ContentCheckChain {
    private val mContentCheckers = mutableListOf<ContentChecker>()

    fun setAddContentCheckers(contentCheckers: List<ContentChecker>) {
        mContentCheckers.addAll(contentCheckers)
    }

    override fun <I, O> proceed(input: I?): O? {
        return proceedAt(0, input)
    }

    private fun <I, O> proceedAt(index: Int, input: I?): O? {
        if (index >= mContentCheckers.size) {
            return input as? O
        }
        val contentChecker = mContentCheckers[index]
        if (!contentChecker.check<I>(input)) {
            return null
        }
        val transformedInput: I? = contentChecker.transform<I, I>(input)
        return proceedAt<I, O>(index + 1, transformedInput)
    }
}
