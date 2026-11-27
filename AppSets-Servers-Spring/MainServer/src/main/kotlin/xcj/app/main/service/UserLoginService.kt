package xcj.app.main.service

import xcj.app.DesignResponse
import xcj.app.main.model.req.ChangePasswordParams
import xcj.app.main.model.req.LoginByOtherDeviceParams
import xcj.app.main.model.req.LoginParams
import xcj.app.main.model.req.SignupParams
import xcj.app.main.model.req.TokenTradeInParams
import xcj.app.main.model.table.mongo.User

interface UserLoginService {

    fun logIn(loginParams: LoginParams, clientIp: String): DesignResponse<String>

    fun signOut(token: String): DesignResponse<Boolean>

    fun signUp(signupParams: SignupParams, clientIp: String): DesignResponse<Boolean>

    fun logOut(token: String, deleteData: Boolean): DesignResponse<String>

    fun logOutByUserId(userId: String, deleteData: Boolean): DesignResponse<String>

    fun addUserToMongo(user: User): DesignResponse<String>

    fun tokenTradeIn(token: String, tokenTradeInParams: TokenTradeInParams): DesignResponse<String>

    fun logInByOtherDevice(token: String, loginParams: LoginByOtherDeviceParams, clientIp: String): DesignResponse<String>

    fun preSignUp(account: String, clientIp: String): DesignResponse<Boolean>

    fun changePassword(token: String, params: ChangePasswordParams): DesignResponse<Boolean>

}

