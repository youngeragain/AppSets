package xcj.app.appsets.im

import kotlinx.parcelize.IgnoredOnParcel
import kotlinx.parcelize.Parcelize
import xcj.app.appsets.server.model.UserRole

@Parcelize
data class MessageFromInfo(
    val uid: String,
    val name: String?,
    val avatarUrl: String? = null,
    val roles: String? = null
) : Bio {
    @IgnoredOnParcel
    override val bioId: String
        get() = uid

    @IgnoredOnParcel
    override val bioName: String
        get() = name ?: uid

    @IgnoredOnParcel
    override var bioUrl: Any? = null

    //ImMessage是否为系统发出的消息，非用户间的普通消息，规则是根据uid判断
    @IgnoredOnParcel
    val isSystem: Boolean
        get() {
            return roles?.contains(UserRole.ROLE_ADMIN) == true
        }
}