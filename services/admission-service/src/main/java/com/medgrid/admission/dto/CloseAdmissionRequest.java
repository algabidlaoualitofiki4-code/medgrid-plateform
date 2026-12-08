package com.medgrid.admission.dto;

import java.util.List;

public record CloseAdmissionRequest(List<ActLine> acts) {
    public record ActLine(String actCode, int quantity) {}
}
