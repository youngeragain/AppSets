package xcj.app.main.service

import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import xcj.app.ApiDesignCode
import xcj.app.ApiDesignPermission
import xcj.app.DesignResponse
import xcj.app.main.dao.mysql.RoleDao
import xcj.app.main.model.req.AddRoleParams
import xcj.app.main.model.req.DeleteRoleParams
import xcj.app.main.model.req.UpdateRoleParams
import xcj.app.main.util.TokenHelper

/**
 * 角色管理。
 *
 * 约束：
 * - 只允许配置白名单中的角色；
 * - 不允许移除最后一个 admin；
 * - admin / sub_admin 都视为管理员，与拦截器语义保持一致。
 */
@Service
class SimpleUserRoleServiceImpl(
    private val tokenHelper: TokenHelper,
    private val roleDao: RoleDao,
    private val operationAuditService: OperationAuditService,
    @Value("\${appsets.roles.allowed:admin,sub_admin,developer,user,vip1,vvip1,ad,seed_member,admin1}")
    allowedRolesConfig: String
) : UserRoleService {

    private val allowedRoles = allowedRolesConfig
        .split(',')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .toSet()

    @Transactional(rollbackFor = [Exception::class])
    override fun addRoleByUid(uid: String, addRoleParams: AddRoleParams): DesignResponse<Boolean> {
        val role = validateRole(addRoleParams.role)
            ?: return DesignResponse(ApiDesignCode.ERROR_CODE_INVALID_PARAMS, "Unknown role:${addRoleParams.role}", false)
        if (!roleDao.isUserExist(addRoleParams.uid)) {
            return DesignResponse(ApiDesignCode.ERROR_CODE_INVALID_PARAMS, "User not found:${addRoleParams.uid}", false)
        }
        val userHasRole = roleDao.isUserHasRole(addRoleParams.uid, role)
        if (userHasRole) {
            return DesignResponse(
                ApiDesignCode.ERROR_CODE_FATAL,
                "The userId:${addRoleParams.uid} has role:$role!",
                false
            )
        }
        val addRoleResult = roleDao.addRole(addRoleParams.uid, role, uid, addRoleParams.addReason)
        return if (addRoleResult == 1) {
            operationAuditService.record(uid, null, "ROLE", addRoleParams.uid, "ROLE_ADD", "role=$role", null)
            DesignResponse(info = "Add role:$role for userId:${addRoleParams.uid} successful!", data = true)
        } else {
            DesignResponse(ApiDesignCode.ERROR_CODE_FATAL, "Add role:$role for userId:${addRoleParams.uid} failed!", false)
        }
    }

    @Transactional(rollbackFor = [Exception::class])
    override fun addRoleByToken(token: String, addRoleParams: AddRoleParams): DesignResponse<Boolean> {
        val uid = tokenHelper.getUidByToken(token)
        return addRoleByUid(uid, addRoleParams)
    }

    @Transactional(rollbackFor = [Exception::class])
    override fun deleteRoleByUid(uid: String, deleteRoleParams: DeleteRoleParams): DesignResponse<Boolean> {
        val role = validateRole(deleteRoleParams.role)
            ?: return DesignResponse(ApiDesignCode.ERROR_CODE_INVALID_PARAMS, "Unknown role:${deleteRoleParams.role}", false)
        val userHasRole = roleDao.isUserHasRole(deleteRoleParams.uid, role)
        if (!userHasRole) {
            return DesignResponse(ApiDesignCode.ERROR_CODE_FATAL, "The userId:${deleteRoleParams.uid} does not have role:$role!", false)
        }
        if (wouldRemoveLastAdmin(deleteRoleParams.uid, role)) {
            return DesignResponse(ApiDesignCode.ERROR_CODE_FORBIDDEN, "Cannot remove the last administrator!", false)
        }
        val deleteUserRoleResult = roleDao.deleteUserRole(deleteRoleParams.uid, role)
        return if (deleteUserRoleResult == 1) {
            operationAuditService.record(uid, null, "ROLE", deleteRoleParams.uid, "ROLE_DELETE", "role=$role", null)
            DesignResponse(info = "Delete userId:${deleteRoleParams.uid} role:$role successful!", data = true)
        } else {
            DesignResponse(info = "Delete userId:${deleteRoleParams.uid} role:$role failed!", data = false)
        }
    }

    @Transactional(rollbackFor = [Exception::class])
    override fun deleteRoleByToken(token: String, deleteRoleParams: DeleteRoleParams): DesignResponse<Boolean> {
        val uid = tokenHelper.getUidByToken(token)
        return deleteRoleByUid(uid, deleteRoleParams)
    }

    @Transactional(rollbackFor = [Exception::class])
    override fun updateRoleByUid(uid: String, updateRoleParams: UpdateRoleParams): DesignResponse<Boolean> {
        val oldRole = validateRole(updateRoleParams.oldRole)
            ?: return DesignResponse(ApiDesignCode.ERROR_CODE_INVALID_PARAMS, "Unknown role:${updateRoleParams.oldRole}", false)
        val newRole = validateRole(updateRoleParams.newRole)
            ?: return DesignResponse(ApiDesignCode.ERROR_CODE_INVALID_PARAMS, "Unknown role:${updateRoleParams.newRole}", false)
        val userHasRole = roleDao.isUserHasRole(updateRoleParams.uid, oldRole)
        if (!userHasRole) {
            return DesignResponse(ApiDesignCode.ERROR_CODE_FATAL, "The userId:${updateRoleParams.uid} has not role:$oldRole", false)
        }
        if (oldRole == newRole) {
            return DesignResponse(data = true, info = "Role is unchanged!")
        }
        if (roleDao.isUserHasRole(updateRoleParams.uid, newRole)) {
            return DesignResponse(ApiDesignCode.ERROR_CODE_FATAL, "The userId:${updateRoleParams.uid} already has role:$newRole!", false)
        }
        if (wouldRemoveLastAdmin(updateRoleParams.uid, oldRole)) {
            return DesignResponse(ApiDesignCode.ERROR_CODE_FORBIDDEN, "Cannot remove the last administrator!", false)
        }
        val updateUserRoleResult = roleDao.updateUserRole(updateRoleParams.uid, oldRole, newRole)
        return if (updateUserRoleResult == 1) {
            operationAuditService.record(uid, null, "ROLE", updateRoleParams.uid, "ROLE_UPDATE", "$oldRole -> $newRole", null)
            DesignResponse(info = "Update userId:${updateRoleParams.uid} role:$oldRole to $newRole successful!", data = true)
        } else {
            DesignResponse(info = "Update userId:${updateRoleParams.uid} role:$oldRole to $newRole failed!", data = false)
        }
    }

    @Transactional(rollbackFor = [Exception::class])
    override fun updateRoleByToken(token: String, updateRoleParams: UpdateRoleParams): DesignResponse<Boolean> {
        val uid = tokenHelper.getUidByToken(token)
        return updateRoleByUid(uid, updateRoleParams)
    }

    override fun userRoleIsAdminByToken(token: String): Boolean {
        val uid = tokenHelper.getUidByToken(token)
        return userRoleIsAdminByUid(uid)
    }

    override fun userRoleIsAdminByUid(uid: String): Boolean {
        val roles = roleDao.getUserRolesByUid(uid).toSet()
        return ApiDesignPermission.UserRoleRequired.ROLE_ADMIN in roles ||
                ApiDesignPermission.UserRoleRequired.ROLE_SUB_ADMIN in roles
    }

    override fun userHasThoseRolesStrict(token: String, rolesNeeded: Array<String>): Boolean {
        val uid = tokenHelper.getUidByToken(token)
        val userRoles = roleDao.getUserRolesByUid(uid).toSet()
        return rolesNeeded.all { it in userRoles }
    }

    override fun userHasThoseRolesNotStrict(token: String, rolesNeeded: Array<String>): Boolean {
        val uid = tokenHelper.getUidByToken(token)
        val userRoles = roleDao.getUserRolesByUid(uid).toSet()
        return rolesNeeded.any { it in userRoles }
    }

    private fun validateRole(role: String?): String? {
        val normalized = role?.trim().orEmpty()
        if (normalized.isEmpty() || normalized !in allowedRoles) {
            return null
        }
        return normalized
    }

    private fun wouldRemoveLastAdmin(targetUid: String, role: String): Boolean {
        if (role != ApiDesignPermission.UserRoleRequired.ROLE_ADMIN) {
            return false
        }
        if (!roleDao.isUserHasRole(targetUid, ApiDesignPermission.UserRoleRequired.ROLE_ADMIN)) {
            return false
        }
        return roleDao.countUsersWithRole(ApiDesignPermission.UserRoleRequired.ROLE_ADMIN) <= 1
    }
}
