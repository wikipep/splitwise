package com.splitwise.application.port.out.system;

import java.time.Instant;
import java.time.LocalDate;

/** Il tempo come dipendenza esplicita: senza, i test su date e scadenze diventano indeterministici. */
public interface ClockPort {

    Instant now();

    LocalDate today();
}
