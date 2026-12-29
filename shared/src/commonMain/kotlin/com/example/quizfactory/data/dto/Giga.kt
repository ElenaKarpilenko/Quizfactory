package com.example.quizfactory.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable internal data class TokenDto(@SerialName("access_token") val accessToken: String)
@Serializable internal data class ModelDto(val id: String)
@Serializable internal data class ModelsDto(val data: List<ModelDto>)
@Serializable internal data class MessageDto(val role: String = "assistant", val content: String)
@Serializable internal data class ChatRequest(
    val model: String, @SerialName("max_tokens") val maxTokens: Int, val messages: List<MessageDto>
)
@Serializable internal data class ChoiceDto(val message: MessageDto)
@Serializable internal data class ChatResponse(val choices: List<ChoiceDto>)
