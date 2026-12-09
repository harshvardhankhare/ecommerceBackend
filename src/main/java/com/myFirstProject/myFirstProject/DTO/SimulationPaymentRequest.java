package com.myFirstProject.myFirstProject.DTO;

import lombok.Data;

@Data
public class SimulationPaymentRequest {
    private Long orderId;
    // SUCCESS or FAILURE
    private String outcome;
}
