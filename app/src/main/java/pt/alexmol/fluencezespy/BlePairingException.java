package pt.alexmol.fluencezespy;

import java.io.IOException;

/**
 * The adapter only talks to a paired device. Trying again does not help, and an adapter may lock itself
 * for some time after several failed attempts.
 */
class BlePairingException extends IOException {

    BlePairingException(String message) {
        super(message);
    }
}
