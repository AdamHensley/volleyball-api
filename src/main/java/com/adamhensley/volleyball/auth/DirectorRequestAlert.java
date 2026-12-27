package com.adamhensley.volleyball.auth;

import com.adamhensley.volleyball.email.EmailSender;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Emails the admins when someone asks to be a director. */
@Component
class DirectorRequestAlert {

    private final EmailSender email;
    private final AccessRules access;
    private final String webUrl;

    DirectorRequestAlert(EmailSender email, AccessRules access, @Value("${app.web-url}") String webUrl) {
        this.email = email;
        this.access = access;
        this.webUrl = webUrl;
    }

    /** Leaves out who asked, so that the email service never gets their name or address. */
    void send() {
        email.send(access.adminEmails(), "Someone asked to be a director", """
                Someone asked to be a director on Sandbagger Sport.

                See who it is, and approve or decline them: %s/directors
                """.formatted(webUrl));
    }
}
