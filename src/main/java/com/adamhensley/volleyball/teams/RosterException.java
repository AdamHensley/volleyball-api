package com.adamhensley.volleyball.teams;

/** The chosen players can't fill the event's teams. The message is shown to the organizer. */
class RosterException extends RuntimeException {

    RosterException(String message) {
        super(message);
    }
}
