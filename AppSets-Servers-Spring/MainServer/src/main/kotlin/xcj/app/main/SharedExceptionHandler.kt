package xcj.app.main

import jakarta.validation.ConstraintViolationException
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.validation.BindException
import org.springframework.web.HttpRequestMethodNotSupportedException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.MissingServletRequestParameterException
import org.springframework.web.bind.annotation.ControllerAdvice
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.method.annotation.HandlerMethodValidationException
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException
import org.springframework.web.servlet.resource.NoResourceFoundException
import xcj.app.ApiDesignCode
import xcj.app.BaseResponseException
import xcj.app.DesignResponse
import xcj.app.util.PurpleLogger

@ControllerAdvice
class SharedExceptionHandler {

    companion object {
        private const val TAG = "SharedExceptionHandler"
    }

    @ExceptionHandler
    fun handException(exception: Exception): ResponseEntity<DesignResponse<*>> {
        val requestId = RequestContext.requestId()
        return when (exception) {
            is BaseResponseException<*> -> {
                PurpleLogger.current.d(TAG, "business exception:${exception.message}, requestId:$requestId")
                ResponseEntity.status(exception.httpStatus).body(
                    exception.response.copy(requestId = requestId)
                )
            }

            is MethodArgumentNotValidException -> {
                val message = exception.bindingResult.fieldErrors.joinToString("; ") {
                    "${it.field}: ${it.defaultMessage}"
                }
                PurpleLogger.current.w(TAG, "validation failed:$message, requestId:$requestId")
                badRequest(message, requestId)
            }

            is BindException -> {
                val message = exception.bindingResult.fieldErrors.joinToString("; ") {
                    "${it.field}: ${it.defaultMessage}"
                }
                badRequest(message, requestId)
            }

            is HandlerMethodValidationException -> {
                val message = exception.allValidationResults.joinToString("; ") {
                    it.resolvableErrors.joinToString(", ") { error -> error.defaultMessage ?: "invalid" }
                }
                badRequest(message, requestId)
            }

            is ConstraintViolationException -> {
                val message = exception.constraintViolations.joinToString("; ") {
                    "${it.propertyPath}: ${it.message}"
                }
                badRequest(message, requestId)
            }

            is MissingServletRequestParameterException -> {
                badRequest("Missing required parameter:${exception.parameterName}", requestId)
            }

            is MethodArgumentTypeMismatchException -> {
                badRequest("Parameter '${exception.name}' has invalid type!", requestId)
            }

            is HttpMessageNotReadableException -> {
                PurpleLogger.current.w(TAG, "message not readable:${exception.message}, requestId:$requestId")
                badRequest("Request body is missing or malformed!", requestId)
            }

            is HttpRequestMethodNotSupportedException -> {
                ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).body(
                    DesignResponse<Nothing>(
                        code = ApiDesignCode.ERROR_CODE_INVALID_PARAMS,
                        info = "HTTP method not supported!",
                        requestId = requestId
                    )
                )
            }

            is NoResourceFoundException -> {
                ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                    DesignResponse<Nothing>(
                        code = ApiDesignCode.ERROR_CODE_INVALID_PARAMS,
                        info = "Resource not found!",
                        requestId = requestId
                    )
                )
            }

            else -> {
                PurpleLogger.current.e(
                    TAG,
                    "unhandled exception:${exception.message}, requestId:$requestId",
                    exception
                )
                ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
                    DesignResponse.somethingWentWrong(data = null).copy(requestId = requestId)
                )
            }
        }
    }

    private fun badRequest(message: String, requestId: String?): ResponseEntity<DesignResponse<*>> {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
            DesignResponse<Nothing>(
                code = ApiDesignCode.ERROR_CODE_INVALID_PARAMS,
                info = message.ifEmpty { "Request parameters are invalid!" },
                requestId = requestId
            )
        )
    }
}
