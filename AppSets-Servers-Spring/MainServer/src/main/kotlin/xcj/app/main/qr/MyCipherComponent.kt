package xcj.app.main.qr

import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component

@Component
class MyCipherComponent(
    @Value("\${appsets.cipher.aes-key-base64:zTXu5jfOEbUWLtlI53X3xrLjBfL70dVXQjYuNlwEQX0=}")
    private val base64WrappedSecretKey: String,
    @Value("\${appsets.cipher.aes-iv-base64:NBBfyzxe4qiWDvZvSAEtmw==}")
    private val base64WrappedIv: String
) {

    private val sCipherWrapper: ThreadLocal<CipherWrapper?> = ThreadLocal()

    fun getCipherWrapper(): CipherWrapper {
        if (sCipherWrapper.get() == null) {
            val cipherWrapper = CipherWrapper(base64WrappedSecretKey, base64WrappedIv)
            cipherWrapper.init()
            sCipherWrapper.set(cipherWrapper)
            return cipherWrapper
        }
        return sCipherWrapper.get()!!
    }

    fun encode(input: String): String {
        return getCipherWrapper().encode(input)
    }

    fun decode(input: String): String {
        return getCipherWrapper().decode(input)
    }
}
