package co.ast.campo.core

/** Reglas del texto de las notas de foto (escritas o dictadas). */
object NoteText {
    const val MAX_LENGTH = 4_000

    /** Texto a guardar: sin espacios sobrantes, máximo [MAX_LENGTH]; null si queda vacío (o sea, "sin nota"). */
    fun normalize(raw: String?): String? = raw?.trim()?.take(MAX_LENGTH)?.trimEnd()?.takeIf { it.isNotEmpty() }

    /** Agrega lo dictado como una línea nueva, con la primera letra en mayúscula. Lo vacío no cambia nada. */
    fun appendDictation(existing: String, dictated: String): String {
        val said = dictated.trim().replaceFirstChar { it.uppercase() }
        if (said.isEmpty()) return existing
        val base = existing.trimEnd()
        return (if (base.isEmpty()) said else "$base\n$said").take(MAX_LENGTH)
    }
}
