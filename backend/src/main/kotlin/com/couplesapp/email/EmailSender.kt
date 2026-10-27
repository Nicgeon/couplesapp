package com.couplesapp.email

import jakarta.mail.Authenticator
import jakarta.mail.Message
import jakarta.mail.PasswordAuthentication
import jakarta.mail.Session
import jakarta.mail.Transport
import jakarta.mail.internet.InternetAddress
import jakarta.mail.internet.MimeMessage
import org.slf4j.LoggerFactory
import java.util.Properties
import java.util.concurrent.Executors

object EmailSender {
    private val log = LoggerFactory.getLogger(EmailSender::class.java)
    private val host = System.getenv("SMTP_HOST")
    private val port = System.getenv("SMTP_PORT") ?: "587"
    private val username = System.getenv("SMTP_USERNAME")
    private val password = System.getenv("SMTP_PASSWORD")
    private val fromAddress = System.getenv("SMTP_FROM") ?: username

    /** Nur für ein lokales Relay ohne TLS: schaltet die Pflicht zur Verschlüsselung und die Prüfung des Serverzertifikats ab (SMTP_INSECURE=true). */
    private val relaxed = System.getenv("SMTP_INSECURE")?.lowercase() == "true"

    private val isConfigured: Boolean
        get() = !host.isNullOrBlank() && !username.isNullOrBlank() && !password.isNullOrBlank()

    /** Der Versand läuft im Hintergrund, damit die Antwort auf „Passwort vergessen“ nicht verrät (durch ihre Dauer), ob es das Konto gibt. */
    private val executor = Executors.newFixedThreadPool(2) { runnable -> Thread(runnable, "mail-sender").apply { isDaemon = true } }

    /** Schickt den Code im Hintergrund; ein Fehler steht nur als Klasse im Log (nie Adresse oder Code). */
    fun sendPasswordResetCodeAsync(to: String, code: String, language: String) {
        executor.execute {
            try {
                sendPasswordResetCode(to, code, language)
            } catch (e: Exception) {
                log.warn("Mail mit dem Reset-Code konnte nicht gesendet werden ({}). SMTP_* und die Verschlüsselung (STARTTLS) prüfen.", e.javaClass.simpleName)
            }
        }
    }

    fun sendPasswordResetCode(to: String, code: String, language: String = com.couplesapp.i18n.Localization.DEFAULT) {
        if (!isConfigured) {
            println("[EmailSender] SMTP nicht konfiguriert - Passwort-Reset-Code für $to lautet: $code")
            return
        }

        val props = Properties().apply {
            put("mail.smtp.auth", "true")
            put("mail.smtp.host", host)
            put("mail.smtp.port", port)
            if (port == "465") {
                put("mail.smtp.ssl.enable", "true")
            } else {
                put("mail.smtp.starttls.enable", "true")
                // Ohne diese Pflicht ließe sich die Verschlüsselung von einem Mitlesenden abschalten und das Passwort ginge im Klartext raus
                put("mail.smtp.starttls.required", (!relaxed).toString())
            }
            put("mail.smtp.ssl.checkserveridentity", (!relaxed).toString())
            // Ohne Zeitgrenzen hinge ein nicht erreichbarer Mailserver die Anfrage für immer auf
            put("mail.smtp.connectiontimeout", "10000")
            put("mail.smtp.timeout", "15000")
            put("mail.smtp.writetimeout", "15000")
        }

        val session = Session.getInstance(
            props,
            object : Authenticator() {
                override fun getPasswordAuthentication() = PasswordAuthentication(username, password)
            }
        )

        val message = MimeMessage(session).apply {
            setFrom(InternetAddress(fromAddress))
            // Genau eine Adresse: parse() würde eine Kommaliste zu mehreren Empfängern machen
            setRecipient(Message.RecipientType.TO, InternetAddress(to, true))
            val (mailSubject, mailBody) = com.couplesapp.i18n.Texts.passwordResetMail(language, code)
            subject = mailSubject
            setText(mailBody)
        }

        Transport.send(message)
    }
}
