package com.splitwise.domain.ledger;

/**
 * Modalita' di suddivisione di una spesa. Viene conservata sulla spesa perche' rappresenta
 * l'<i>intento</i> dell'utente: senza di essa, riaprire una spesa per modificarla significherebbe
 * mostrare importi risolti e perdere l'informazione "era 55/45".
 */
public enum SplitStrategy {

    /** Parti uguali fra i partecipanti selezionati. */
    EQUAL,

    /** Importo esatto per ciascuno; la somma deve corrispondere al totale. */
    EXACT_AMOUNTS,

    /** Percentuali; la somma deve essere 100. */
    PERCENTAGE,

    /** Quote relative (2 quote alla coppia, 1 al single). */
    SHARES,

    /** Parti uguali piu' un supplemento/sconto individuale ("il mio dolce"). */
    ADJUSTMENT
}
