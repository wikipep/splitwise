package com.splitwise.adapter.rest.dto;

import com.splitwise.domain.shared.CurrencyCode;
import com.splitwise.domain.shared.Money;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * Importo sul filo HTTP.
 * <p>
 * {@code amount} e' una <b>stringa</b>, non un numero JSON: i numeri JSON vengono interpretati
 * come double da Dart e da JavaScript, e 0.1 + 0.2 non fa 0.3. Un contratto che passa il denaro
 * come numero e' un contratto che perde centesimi.
 */
public record MoneyDto(
        @NotBlank
        @Pattern(regexp = "^-?\\d{1,15}(\\.\\d{1,4})?$", message = "importo non valido")
        String amount,

        @NotBlank
        @Pattern(regexp = "^[A-Za-z]{3}$", message = "codice valuta ISO-4217 non valido")
        String currency) {

    public Money toDomain() {
        return Money.of(amount, CurrencyCode.of(currency));
    }

    public static MoneyDto from(Money money) {
        return new MoneyDto(money.amount().toPlainString(), money.currency().code());
    }
}
