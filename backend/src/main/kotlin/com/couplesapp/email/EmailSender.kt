package com.couplesapp.email

import jakarta.mail.Authenticator
import jakarta.mail.Message
import jakarta.mail.PasswordAuthentication
import jakarta.mail.Session
import jakarta.mail.Transport
import jakarta.mail.internet.InternetAddress
import jakarta.mail.internet.MimeMessage
import java.util.Properties

object EmailSender {
    private val host = System.getenv("SMTP_HOST")
    private val port = System.getenv("SMTP_PORT") ?: "587"
    private val username = System.getenv("SMTP_USERNAME")
    private val password = System.getenv("SMTP_PASSWORD")
    private val fromAddress = System.getenv("SMTP_FROM") ?: username

    private val isConfigured: Boolean
        get() = !host.isNullOrBlank() && !username.isNullOrBlank() && !password.isNullOrBlank()

    fun sendPasswordResetCode(to: String, code: String) {
        if (!isConfigured) {
            println("[EmailSender] SMTP nicht konfiguriert - Passwort-Reset-Code für $to lautet: $code")
            return
        }

        val props = Properties().apply {
            put("mail.smtp.auth", "true")
            put("mail.smtp.starttls.enable", "true")
            put("mail.smtp.host", host)
            put("mail.smtp.port", port)
        }

        val session = Session.getInstance(
            props,
            object : Authenticator() {
                override fun getPasswordAuthentication() = PasswordAuthentication(username, password)
            }
        )

        val message = MimeMessage(session).apply {
            setFrom(InternetAddress(fromAddress))
            setRecipients(Message.RecipientType.TO, InternetAddress.parse(to))
            subject = "Dein Code zum Zurücksetzen des Passworts"
            setText(
                "Dein Code zum Zurücksetzen deines Passworts in der Couples App: $code\n\n" +
                    "Der Code ist 15 Minuten gültig. Falls du das nicht angefordert hast, " +
                    "kannst du diese E-Mail einfach ignorieren."
            )
        }

        Transport.send(message)
    }
}
