package com.adamhensley.volleyball.brackets;

/** The teams aren't ready for this. The message is shown to the organizer. */
class BracketException extends RuntimeException {

    BracketException(String message) {
        super(message);
    }
}
