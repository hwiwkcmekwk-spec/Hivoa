package com.example.network

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import java.io.IOException
import java.net.SocketTimeoutException
import kotlin.math.min
import kotlin.math.pow
import kotlin.random.Random

/**
 * Typed failure categories for repository, parser, and sing-box core lifecycles.
 * Avoids swallowing raw exceptions or returning ambiguous null/empty states.
 */
sealed class AppError {
    abstract val userMessage: String
    abstract val isRetryable: Boolean

    data class HttpError(
        val code: Int,
        val url: String,
        val bodySnippet: String = ""
    ) : AppError() {
        override val isRetryable: Boolean
            get() = code == 408 || code == 429 || code in 500..599

        override val userMessage: String
            get() = when (code) {
                404 -> "منبع یافت نشد (HTTP 404)."
                401, 403 -> "دسترسی به منبع مسدود یا غیرمجاز است (HTTP $code)."
                429 -> "تعداد درخواست‌ها بیش از حد مجاز است (HTTP 429)."
                in 500..599 -> "خطای موقت سرور منبع (HTTP $code)."
                else -> "خطای HTTP $code در ارتباط با منبع."
            }
    }

    data class InvalidConfigError(
        val source: String,
        val reason: String
    ) : AppError() {
        override val isRetryable: Boolean = false
        override val userMessage: String = "ساختار کانفیگ نامعتبر است ($reason)."
    }

    data class TimeoutError(
        val timeoutMs: Long,
        val url: String = ""
    ) : AppError() {
        override val isRetryable: Boolean = true
        override val userMessage: String = "پاسخ در زمان مجاز (${timeoutMs}ms) دریافت نشد."
    }

    data class NetworkError(
        val message: String,
        val cause: Throwable? = null
    ) : AppError() {
        override val isRetryable: Boolean = true
        override val userMessage: String =
            if (message.isNotBlank()) "خطای شبکه: ${message.take(64)}" else "عدم برقراری ارتباط شبکه."
    }

    data class CoreStartError(
        val stage: String,
        val rawReason: String,
        val recoverable: Boolean
    ) : AppError() {
        override val isRetryable: Boolean = recoverable
        override val userMessage: String = when {
            rawReason.contains("XHTTP", ignoreCase = true) -> rawReason
            rawReason.contains("reality", ignoreCase = true) -> "پارامترهای Reality ناقص یا نامعتبر است."
            rawReason.contains("address already in use", ignoreCase = true) -> "پورت داخلی مشغول است؛ دوباره تلاش کنید."
            rawReason.contains("unknown field", ignoreCase = true) -> "فیلد ناسازگار با نسخه فعلی هسته sing-box."
            rawReason.contains("permission", ignoreCase = true) -> "مجوز VPN توسط سیستم تایید نشد."
            rawReason.isNotBlank() -> rawReason.take(120)
            else -> "راه‌اندازی هسته VPN در مرحله $stage ناموفق بود."
        }
    }

    fun toException(): AppErrorException = AppErrorException(this)
}

class AppErrorException(val appError: AppError) : Exception(appError.userMessage)

/**
 * Exhaustive result wrapper for network, parsing, and core operations.
 */
sealed class AppResult<out T> {
    data class Success<out T>(val data: T) : AppResult<T>()
    data class Failure(val error: AppError) : AppResult<Nothing>()

    val isSuccess: Boolean get() = this is Success
    val isFailure: Boolean get() = this is Failure

    fun getOrNull(): T? = (this as? Success)?.data
    fun errorOrNull(): AppError? = (this as? Failure)?.error

    inline fun <R> map(transform: (T) -> R): AppResult<R> = when (this) {
        is Success -> Success(transform(data))
        is Failure -> this
    }

    inline fun onSuccess(block: (T) -> Unit): AppResult<T> {
        if (this is Success) block(data)
        return this
    }

    inline fun onFailure(block: (AppError) -> Unit): AppResult<T> {
        if (this is Failure) block(error)
        return this
    }
}

data class RetryPolicy(
    val maxAttempts: Int = 3,
    val initialDelayMs: Long = 350L,
    val maxDelayMs: Long = 4_000L,
    val multiplier: Double = 2.0,
    val jitterRatio: Double = 0.20
) {
    fun nextDelayMs(attemptIndex: Int): Long {
        val exp = initialDelayMs * multiplier.pow(attemptIndex.toDouble())
        val capped = min(exp.toLong(), maxDelayMs).coerceAtLeast(50L)
        val jitterSpread = (capped * jitterRatio).toLong()
        val jitter = if (jitterSpread > 0L) Random.nextLong(-jitterSpread, jitterSpread + 1L) else 0L
        return (capped + jitter).coerceAtLeast(50L)
    }
}

/**
 * Executes [block] with bounded exponential backoff + jitter.
 * - Never swallows [CancellationException] (preserves structured concurrency).
 * - Fails fast on non-retryable errors (e.g. HTTP 404/401/403, invalid JSON/config).
 */
suspend fun <T> withExponentialBackoff(
    policy: RetryPolicy = RetryPolicy(),
    block: suspend (attempt: Int) -> AppResult<T>
): AppResult<T> {
    var lastFailure: AppResult.Failure? = null
    for (attempt in 0 until policy.maxAttempts.coerceAtLeast(1)) {
        val result = try {
            block(attempt)
        } catch (ce: CancellationException) {
            throw ce
        } catch (te: SocketTimeoutException) {
            AppResult.Failure(AppError.TimeoutError(timeoutMs = policy.maxDelayMs, url = te.message.orEmpty()))
        } catch (io: IOException) {
            AppResult.Failure(AppError.NetworkError(message = io.message ?: "IO error", cause = io))
        } catch (e: Throwable) {
            AppResult.Failure(AppError.NetworkError(message = e.message ?: e.javaClass.simpleName, cause = e))
        }

        if (result is AppResult.Success) {
            return result
        }

        val failure = result as AppResult.Failure
        lastFailure = failure

        val isLastAttempt = attempt >= policy.maxAttempts - 1
        if (!failure.error.isRetryable || isLastAttempt) {
            return failure
        }

        delay(policy.nextDelayMs(attempt))
    }
    return lastFailure ?: AppResult.Failure(AppError.NetworkError("تمام تلاش‌های مجدد ناموفق بود."))
}
