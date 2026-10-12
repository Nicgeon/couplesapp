package com.couplesapp.security

/** Regeln für neue Passwörter. bcrypt liest nur die ersten 72 Byte, darum ist das die Obergrenze. */
object PasswordPolicy {
    const val MIN_LENGTH = 8
    const val MAX_BYTES = 72

    sealed interface Result {
        data object Ok : Result
        data class Bad(val message: String) : Result
    }

    // Die häufigsten Passwörter (kleine Auswahl); deckt das Offensichtliche ab, ohne eine große Liste mitzuliefern
    private val COMMON = setOf(
        "12345678", "123456789", "1234567890", "password", "password1", "passwort", "passwort1", "qwertyui", "qwertz123",
        "qwerty123", "11111111", "00000000", "iloveyou", "abc12345", "abcd1234", "letmein1", "welcome1", "monkey123",
        "dragon123", "sunshine", "princess", "football", "baseball", "superman", "trustno1", "master123", "hallo1234",
        "hallo123", "schatzi1", "schatz123", "liebe123", "ichliebedich", "123123123", "987654321", "asdfghjk", "zxcvbnm1"
    )

    fun check(password: String, email: String?): Result {
        if (password.length < MIN_LENGTH) return Result.Bad("Passwort muss mindestens $MIN_LENGTH Zeichen lang sein")
        if (password.toByteArray().size > MAX_BYTES) return Result.Bad("Passwort darf höchstens $MAX_BYTES Bytes lang sein")
        if (password.toSet().size < 3) return Result.Bad("Passwort ist zu einfach")
        val lower = password.lowercase()
        if (lower in COMMON) return Result.Bad("Passwort ist zu einfach")
        val mail = email?.trim()?.lowercase()
        if (!mail.isNullOrEmpty() && (lower == mail || lower == mail.substringBefore('@'))) return Result.Bad("Passwort darf nicht der E-Mail-Adresse entsprechen")
        return Result.Ok
    }
}
