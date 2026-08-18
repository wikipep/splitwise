package com.splitwise.application.port.out.system;

import java.util.UUID;

/**
 * Generazione degli identificativi. Astratta per due motivi: rende i test riproducibili e
 * consente di passare a UUID ordinabili nel tempo (v7) senza toccare i casi d'uso.
 */
public interface IdGenerator {

    UUID newId();
}
