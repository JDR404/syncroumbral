package app.syncroapp.umbral

/**
 * Qué sale del móvil de cada notificación. Lógica pura (sin Android) para poder probarla: la decisión se toma aquí, antes de
 * leer o serializar el contenido, y el PC no puede cambiarla.
 */
object NotifPolicy {
    /** El orden importa: de menos a más información. */
    enum class Level { NONE, BASIC, FULL }

    data class Rules(
        val enabled: Boolean = true,
        val protectSensitive: Boolean = true,
        /** Para las apps sin elección propia. Con NONE, solo se comparten las que el usuario autorice. */
        val defaultLevel: Level = Level.FULL,
        val apps: Map<String, Level> = emptyMap(),
    )

    /** Lo que el usuario permite para una app, sin mirar el contenido. */
    fun appLevel(rules: Rules, pkg: String): Level =
        if (!rules.enabled) Level.NONE else rules.apps[pkg] ?: rules.defaultLevel

    /** Nivel de una notificación concreta: la protección de códigos solo puede bajarlo, nunca subirlo. */
    fun level(rules: Rules, pkg: String, secret: Boolean, vararg texts: CharSequence?): Level {
        val app = appLevel(rules, pkg)
        return if (app == Level.FULL && rules.protectSensitive && (secret || looksSensitive(*texts))) Level.BASIC else app
    }

    private val WORDS = Regex(
        "(?i)c[oó]digo|\\bcode\\b|verifica|verification|\\botp\\b|\\bpin\\b|\\bclave\\b|\\btoken\\b|2fa|contraseña|password|passcode|" +
            "autentica|authentication"
    )
    // De 4 a 8 cifras, seguidas o separadas por un espacio o guion («123456», «123-456», «G-123456»).
    private val DIGITS = Regex("(?<!\\d)\\d(?:[ -]?\\d){3,7}(?!\\d)")

    /** Heurística: palabra de verificación y un número corto. No reconoce todos los códigos. */
    fun looksSensitive(vararg texts: CharSequence?): Boolean {
        val all = texts.filterNotNull().joinToString(" ")
        return WORDS.containsMatchIn(all) && DIGITS.containsMatchIn(all)
    }

    /**
     * Identificador que ve el PC. La clave de Android incluye la etiqueta de la notificación, que en algunas apps lleva números o
     * nombres: cuando solo se comparte lo básico se envía un resumen en su lugar.
     */
    fun publicKey(key: String, level: Level): String =
        if (level == Level.FULL) key
        else "h:" + java.security.MessageDigest.getInstance("SHA-256").digest(key.toByteArray())
            .take(12).joinToString("") { "%02x".format(it) }
}
