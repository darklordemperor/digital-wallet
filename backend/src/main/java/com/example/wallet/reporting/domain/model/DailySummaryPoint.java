package com.example.wallet.reporting.domain.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public record DailySummaryPoint(LocalDate date, BigDecimal totalIn, BigDecimal totalOut, int transferCount) {}
