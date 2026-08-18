package com.splitwise.application.dto;

import com.splitwise.domain.ledger.ExpenseRevision;
import com.splitwise.domain.ledger.FieldChange;

import java.time.Instant;
import java.util.List;

public record ExpenseRevisionView(int revisionNo,
                                  ExpenseRevision.RevisionType type,
                                  UserRef actor,
                                  Instant at,
                                  List<FieldChange> changes) {
}
