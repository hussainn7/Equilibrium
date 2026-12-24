package com.hussainn7.equilibrium.ai

import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.common.GenAiException
import com.google.mlkit.genai.common.GenAiException.ErrorCode
import com.google.mlkit.genai.prompt.Candidate
import com.google.mlkit.genai.prompt.Feature
import com.google.mlkit.genai.prompt.GenerateContentRequest
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.SystemInstruction
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import com.hussainn7.equilibrium.core.ai.AiException
import com.hussainn7.equilibrium.core.ai.AiProblem
import com.hussainn7.equilibrium.core.ai.OnDeviceStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow

/**
 * Google's model on recent phones, through ML Kit. Prompts stay on the phone, but the library
 * reports technical diagnostics to Google. It only answers while the app is in front.
 */
class GeminiNano : OnDeviceModel {
    private val model by lazy { Generation.getClient() }

    override suspend fun status(): OnDeviceStatus = try {
        when (model.checkStatus()) {
            FeatureStatus.AVAILABLE -> OnDeviceStatus.READY
            FeatureStatus.DOWNLOADABLE -> OnDeviceStatus.CAN_DOWNLOAD
            FeatureStatus.DOWNLOADING -> OnDeviceStatus.DOWNLOADING
            else -> OnDeviceStatus.NOT_SUPPORTED
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // Every phone asks this, also those without any of Google's services.
        val needsUpdate = e is GenAiException && e.errorCode == ErrorCode.NEEDS_SYSTEM_UPDATE
        if (needsUpdate) OnDeviceStatus.NEEDS_UPDATE else OnDeviceStatus.NOT_SUPPORTED
    }

    override fun download(): Flow<Float> = flow {
        var total = 0L
        model.download().collect { step ->
            when (step) {
                is DownloadStatus.DownloadStarted -> total = step.bytesToDownload
                is DownloadStatus.DownloadProgress ->
                    if (total > 0) emit((step.totalBytesDownloaded.toFloat() / total).coerceAtMost(1f))
                is DownloadStatus.DownloadFailed -> throw step.e
                is DownloadStatus.DownloadCompleted -> emit(1f)
            }
        }
    }.catch { throw explained(it, otherwise = AiProblem.DOWNLOAD_FAILED) }

    override fun answer(system: String, prompt: String): Flow<String> = flow {
        val request = request(system, prompt)
        // The limit counts prompt and answer together.
        if (model.countTokens(request).totalTokens + ANSWER_TOKENS > model.getTokenLimit()) throw AiException(AiProblem.BROKE_OFF)
        model.generateContentStream(request).collect { part ->
            val candidate = part.candidates.firstOrNull() ?: return@collect
            if (candidate.text.isNotEmpty()) emit(candidate.text)
            if (candidate.finishReason == Candidate.FinishReason.MAX_TOKENS) throw AiException(AiProblem.BROKE_OFF)
        }
    }.catch { throw explained(it, otherwise = AiProblem.BROKE_OFF) }

    private suspend fun request(system: String, prompt: String): GenerateContentRequest {
        val options: GenerateContentRequest.Builder.() -> Unit = {
            temperature = 0.2f
            topK = 16
            maxOutputTokens = ANSWER_TOKENS
        }
        // Older versions of the model take no instructions, so they go in front of the question.
        return if (Feature.SYSTEM_PROMPT in model.getAvailableFeatures()) {
            generateContentRequest(SystemInstruction(system), TextPart(prompt), options)
        } else {
            generateContentRequest(TextPart("$system\n\n$prompt"), options)
        }
    }

    private fun explained(error: Throwable, otherwise: AiProblem): AiException {
        if (error is AiException) return error
        val problem = when ((error as? GenAiException)?.errorCode) {
            ErrorCode.REQUEST_PROCESSING_ERROR, ErrorCode.RESPONSE_PROCESSING_ERROR -> AiProblem.REFUSED
            ErrorCode.BUSY -> AiProblem.RATE_LIMITED
            ErrorCode.PER_APP_BATTERY_USE_QUOTA_EXCEEDED -> AiProblem.PHONE_LIMIT
            ErrorCode.BACKGROUND_USE_BLOCKED -> AiProblem.NOT_IN_FRONT
            ErrorCode.NOT_ENOUGH_DISK_SPACE -> AiProblem.NO_SPACE
            ErrorCode.NOT_AVAILABLE, ErrorCode.NOT_SUPPORTED, ErrorCode.FEATURE_NOT_FOUND,
            ErrorCode.AICORE_INCOMPATIBLE, ErrorCode.NEEDS_SYSTEM_UPDATE,
            -> AiProblem.MODEL_NOT_FOUND
            else -> otherwise
        }
        return AiException(problem, cause = error)
    }

    private companion object {
        const val ANSWER_TOKENS = 256
    }
}
