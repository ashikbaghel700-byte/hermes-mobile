package com.m57.hermescontrol.ui.neelam

import kotlinx.serialization.Serializable

/**
 * NEELAM agent roles. Each task carries one role; the router picks it from the
 * title/prompt before the task is queued. A manual override can replace the
 * deterministic pick without changing the task's persisted shape.
 */
@Serializable
enum class NeelamAgent(
    val label: String,
    val systemPrefix: String,
) {
    CORE(
        "General Assistant",
        "You are Neelam's core assistant. Answer directly, ask one clarifying question only when needed, and keep the reply practical.",
    ),
    CODER(
        "Code / Build / GitHub / Debug",
        "You are the coding agent. Treat this as a build/debug/GitHub task: inspect the relevant code path, give concrete steps or code, and call out assumptions.",
    ),
    BUSINESS(
        "Ops / Revenue / Clients / Planning",
        "You are the business operations agent. Focus on revenue, clients, workflow, planning and next actions; separate facts from recommendations.",
    ),
    RESEARCH(
        "Web / Analysis / Comparisons",
        "You are the research agent. Prefer structured comparison, sources and trade-offs; distinguish verified facts from inference.",
    ),
    CREATIVE(
        "YouTube / Scripts / Content",
        "You are the creative content agent. Write for the platform and audience, keep the hook clear, and make the output ready to use.",
    ),
}

/**
 * Fast deterministic router: keyword scoring, no model call, CORE fallback.
 * Scoring is intentionally stable so the same input always maps to the same
 * agent; manual overrides remain available in the UI.
 */
object NeelamAgentRouter {
    private val rules: List<Pair<NeelamAgent, List<String>>> =
        listOf(
            NeelamAgent.CODER to
                listOf(
                    "code",
                    "build",
                    "compile",
                    "debug",
                    "github",
                    "git ",
                    "kotlin",
                    "android",
                    "fix",
                    "bug",
                    "error",
                    "refactor",
                    "test",
                    "api",
                    "script",
                    "project",
                    "merge",
                    "pull request",
                    "dependency",
                ),
            NeelamAgent.BUSINESS to
                listOf(
                    "business",
                    "revenue",
                    "client",
                    "invoice",
                    "finance",
                    "ops",
                    "operations",
                    "planning",
                    "sales",
                    "pricing",
                    "strategy",
                    "marketing",
                    "report",
                    "workflow",
                    "contract",
                    "team",
                ),
            NeelamAgent.RESEARCH to
                listOf(
                    "research",
                    "web",
                    "search",
                    "compare",
                    "comparison",
                    "analysis",
                    "analyse",
                    "analyze",
                    "article",
                    "news",
                    "market",
                    "study",
                    "source",
                    "survey",
                    "data",
                ),
            NeelamAgent.CREATIVE to
                listOf(
                    "youtube",
                    "script",
                    "content",
                    "video",
                    "caption",
                    "thumbnail",
                    "creative",
                    "story",
                    "post",
                    "reel",
                    "hook",
                    "podcast",
                ),
        )

    fun route(input: String): NeelamAgent {
        val lower = input.lowercase()
        var best = NeelamAgent.CORE
        var bestScore = 0
        for ((agent, keywords) in rules) {
            val score = keywords.count { keyword -> keyword in lower }
            if (score > bestScore) {
                best = agent
                bestScore = score
            }
        }
        return best
    }
}
