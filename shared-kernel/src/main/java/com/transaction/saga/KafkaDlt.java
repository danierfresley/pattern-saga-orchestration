package com.transaction.saga;

public final class KafkaDlt {

    public static String dltTopic(String originalTopic) {
        return originalTopic + ".DLT";
    }

    private KafkaDlt() {
    }
}
