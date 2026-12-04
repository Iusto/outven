package com.example.outven.service.security;

import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class AccountSessionInvalidation {
    private final SessionRegistry sessions;

    public AccountSessionInvalidation(SessionRegistry sessions) {
        this.sessions = sessions;
    }

    @TransactionalEventListener
    public void expireSessions(AccountAccessChanged event) {
        for (Object principal : sessions.getAllPrincipals()) {
            if (principal instanceof UserDetails user && user.getUsername().equals(event.memberId())) {
                sessions.getAllSessions(principal, false).forEach(SessionInformation::expireNow);
            }
        }
    }
}
