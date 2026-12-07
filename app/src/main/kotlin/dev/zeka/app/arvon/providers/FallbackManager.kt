package dev.zeka.app.arvon.providers

import kotlinx.coroutines.CancellationException

/**
 * Sağlayıcı zinciri: birincil -> ikincil -> ek sağlayıcılar -> çevrimdışı.
 * Bulut sağlayıcılarına sohbet geçmişi varsayılan olarak gönderilmez.
 */
class FallbackManager(
    @Volatile var primary: ProviderInterface,
    @Volatile var secondary: ProviderInterface,
    private val lastResort: ProviderInterface = OfflineProvider(),
    @Volatile var additionalProviders: List<ProviderInterface> = emptyList()
) {
    @Volatile
    var lastFailures: List<String> = emptyList()
        private set

    suspend fun generateResponse(
        messages: List<Message>,
        options: ProviderOptions = ProviderOptions(),
        allowExternalConversationContext: Boolean = false
    ): Response {
        val failures = mutableListOf<String>()
        val chain = listOf(primary, secondary) + additionalProviders + lastResort
        for (provider in chain.distinctBy { it.providerType }) {
            if (!provider.isAvailable()) {
                failures += "${provider.providerType.key}: hazır değil"
                continue
            }
            try {
                val providerMessages = if (
                    provider.providerType !in setOf(
                        ProviderType.OLLAMA, ProviderType.OFFLINE, ProviderType.LOCAL_MODEL
                    ) && !allowExternalConversationContext
                ) {
                    val system = messages.firstOrNull { it.role == "system" }
                    val latestUser = messages.lastOrNull { it.role == "user" }
                    listOfNotNull(system, latestUser)
                } else messages
                val response = provider.generate(providerMessages, options)
                lastFailures = failures
                return response
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failures += "${provider.providerType.key}: ${e.message ?: e.javaClass.simpleName}"
            }
        }
        lastFailures = failures
        throw IllegalStateException("Hiçbir sağlayıcı yanıt veremedi: ${failures.joinToString("; ")}")
    }

    fun checkHealth(): Pair<Boolean, Boolean> = Pair(primary.isAvailable(), secondary.isAvailable())

    fun reset() { lastFailures = emptyList() }
}
