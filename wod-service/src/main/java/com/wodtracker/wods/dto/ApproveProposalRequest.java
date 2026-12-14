package com.wodtracker.wods.dto;

import java.time.LocalDate;

/** @param date date of the WOD created from the proposal; today (application time zone) when omitted */
public record ApproveProposalRequest(LocalDate date) {
}
