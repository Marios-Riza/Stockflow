package com.stockflow.dto;

import com.stockflow.model.SalesOrderStatus;
import jakarta.validation.constraints.NotNull;

public record SalesOrderStatusRequest(@NotNull SalesOrderStatus status) {}
