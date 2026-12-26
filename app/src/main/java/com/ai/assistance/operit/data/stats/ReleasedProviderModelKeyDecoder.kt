package com.ai.assistance.operit.data.stats

import com.ai.assistance.operit.data.model.ApiProviderType
import com.ai.assistance.operit.data.model.FunctionType

internal data class ReleasedProviderModelKey(
    val storedProviderModel: String,
    val provider: String,
    val model: String,
)

/** Decodes released `provider:model` keys stored as `provider_model`. */
internal object ReleasedProviderModelKeyDecoder {
    private val builtInProviderAliases = ApiProviderType.entries.associate { it.name to it.name }
    private val preProviderFunctionKeys = FunctionType.entries.map { it.name }.toSet() + "FILE_BINDING"

    fun decode(
        encoded: String,
        additionalProviderAliases: Map<String, String> = emptyMap(),
    ): ReleasedProviderModelKey {
        require(encoded !in preProviderFunctionKeys) {
            "released token key is a pre-provider function key: $encoded"
        }
        val aliases = buildMap {
            putAll(builtInProviderAliases)
            additionalProviderAliases.forEach { (rawAlias, rawIdentity) ->
                val alias = rawAlias.trim()
                val identity = rawIdentity.trim()
                require(alias.isNotEmpty() && identity.isNotEmpty())
                val previous = put(alias, identity)
                require(previous == null || previous == identity)
            }
        }
        // Only a known provider alias can identify a released provider/model key. Keys from the
        // pre-provider/model format (for example FILE_BINDING) must stay unassigned instead of
        // being decoded as an unknown provider.
        val known = aliases.keys.sortedByDescending(String::length)
            .firstOrNull { encoded.startsWith("${it}_") }
            ?: throw IllegalArgumentException(
                "released token key does not reference a known provider: $encoded"
            )
        val separator = known.length
        require(separator > 0 && separator < encoded.lastIndex) {
            "released token key does not contain a provider and model: $encoded"
        }
        val providerAlias = encoded.substring(0, separator)
        val model = encoded.substring(separator + 1)
        return ReleasedProviderModelKey(
            storedProviderModel = "$providerAlias:$model",
            provider = aliases.getValue(providerAlias),
            model = model,
        )
    }

    /** Used by migration code for released keys from before provider/model identities existed. */
    fun decodeOrNull(
        encoded: String,
        additionalProviderAliases: Map<String, String> = emptyMap(),
    ): ReleasedProviderModelKey? =
        try {
            decode(encoded, additionalProviderAliases)
        } catch (_: IllegalArgumentException) {
            null
        }
}
