package dev.zeka.core.agents

import dev.zeka.core.chat.ChatMessage
import dev.zeka.core.llm.LlmEngine
import dev.zeka.core.llm.LlmOptions
import dev.zeka.core.workspace.CommandRunner
import dev.zeka.core.workspace.Workspace

enum class AgentRole(val label: String) {
    SOFTWARE_DEV("Yazılım Geliştirici"),
    GAME_DEV("Oyun Geliştirici"),
    RESEARCH("Araştırmacı"),
    PLANNER("Planlayıcı"),
    CODE_REVIEW("Kod İnceleme"),
    DEBUGGER("Hata Ayıklama"),
    SECURITY("Güvenlik Analizi"),
    DESIGN("Tasarım"),
    TESTER("Test"),
    DATA_ANALYST("Veri Analizi"),
    DOCUMENTATION("Dokümantasyon"),
    PROJECT_MANAGER("Proje Yöneticisi"),
}

data class Agent(
    val role: AgentRole,
    val description: String,
    val capabilities: List<String>,
)

class AgentRegistry {
    fun all(): List<Agent> = listOf(
        Agent(AgentRole.SOFTWARE_DEV, "Yazılım mimarisi ve kod üretimi uzmanı.", listOf("kod yazma", "mimari", "refactoring")),
        Agent(AgentRole.GAME_DEV, "Oyun mekaniği ve oyun motoru uzmanı.", listOf("oyun tasarımı", "mekanik", "Unity", "Godot")),
        Agent(AgentRole.RESEARCH, "Bilgi toplama ve karşılaştırma uzmanı.", listOf("araştırma", "kaynak karşılaştırma")),
        Agent(AgentRole.PLANNER, "Görevleri alt adımlara ayırma uzmanı.", listOf("planlama", "görev dağıtımı")),
        Agent(AgentRole.CODE_REVIEW, "Kod kalitesi ve inceleme uzmanı.", listOf("kod inceleme", "kalite analizi")),
        Agent(AgentRole.DEBUGGER, "Hata bulma ve düzeltme uzmanı.", listOf("hata ayıklama", "log analizi")),
        Agent(AgentRole.SECURITY, "Güvenlik açığı tespit uzmanı.", listOf("güvenlik analizi", "risk değerlendirme")),
        Agent(AgentRole.DESIGN, "Kullanıcı arayüzü ve deneyim tasarımcısı.", listOf("UI/UX", "tasarım")),
        Agent(AgentRole.TESTER, "Test senaryosu üretme ve test uzmanı.", listOf("birim test", "entegrasyon testi")),
        Agent(AgentRole.DATA_ANALYST, "Veri analizi ve görselleştirme uzmanı.", listOf("veri analizi", "istatistik")),
        Agent(AgentRole.DOCUMENTATION, "Teknik dokümantasyon uzmanı.", listOf("dokümantasyon", "README")),
        Agent(AgentRole.PROJECT_MANAGER, "Proje takibi ve koordinasyon uzmanı.", listOf("proje yönetimi", "durum raporu")),
    )

    fun get(role: AgentRole): Agent = all().first { it.role == role }
}

data class AgentResult(
    val role: AgentRole,
    val output: String,
    val durationMs: Long,
)

class Orchestrator(
    private val llm: LlmEngine,
    private val registry: AgentRegistry = AgentRegistry(),
    private val workspace: Workspace,
    private val commandRunner: CommandRunner,
) {
    suspend fun delegate(task: String, roles: List<AgentRole>): List<AgentResult> {
        return roles.map { role ->
            val start = System.currentTimeMillis()
            val agent = registry.get(role)
            val prompt = "Görev: $task\n\nSen ${agent.description} " +
                "Ajan olarak bu görevi üstlen ve ayrıntılı sonucunu üret."
            val out = llm.generate(
                listOf(ChatMessage(ChatMessage.Role.USER, prompt)),
                options = LlmOptions(maxTokens = 600),
            )
            AgentResult(role, out, System.currentTimeMillis() - start)
        }
    }

    suspend fun review(role: AgentRole, work: String): String {
        val agent = registry.get(role)
        val prompt = "Aşağıdaki çalışmayı ${agent.description} olarak eleştirel biçimde incele. " +
            "Hataları, riskleri ve iyileştirme önerilerini madde madde listele:\n\n$work"
        return llm.generate(
            listOf(ChatMessage(ChatMessage.Role.USER, prompt)),
            options = LlmOptions(maxTokens = 600),
        )
    }

    suspend fun compare(role: AgentRole, task: String): Map<String, String> {
        val roles = listOf(role, AgentRole.CODE_REVIEW, AgentRole.PROJECT_MANAGER).distinct()
        val results = delegate(task, roles)
        return results.associate { it.role.label to it.output }
    }
}
