package com.agenticreporter.questions;

/** Lets another thread interrupt the work on a question, but never the storing of its result. */
final class WorkingThread {

    private final Thread thread = Thread.currentThread();
    private boolean over;

    synchronized void interrupt() {
        if (!over) {
            thread.interrupt();
        }
    }

    /** From now on nobody interrupts this thread, and an interrupt that has already come is forgotten. */
    synchronized void isOver() {
        over = true;
        Thread.interrupted();
    }
}
