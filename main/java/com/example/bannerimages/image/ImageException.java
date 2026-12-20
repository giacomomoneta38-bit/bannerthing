package com.example.bannerimages.image;

/** A problem with a user-supplied image or URL. The message is safe to show to players. */
public class ImageException extends Exception {
    public ImageException(String message) {
        super(message);
    }

    public ImageException(String message, Throwable cause) {
        super(message, cause);
    }
}
