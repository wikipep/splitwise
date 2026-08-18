package com.splitwise.application.port.in.expense;

import com.splitwise.application.common.Page;
import com.splitwise.application.common.PageQuery;
import com.splitwise.application.dto.ExpenseView;
import com.splitwise.application.port.out.persistence.ExpenseFilter;
import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.user.UserId;

public interface ListGroupExpensesUseCase {

    Page<ExpenseView> list(UserId actor, GroupId groupId, ExpenseFilter filter, PageQuery page);
}
