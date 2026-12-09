package com.myFirstProject.myFirstProject.DTO;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class SimulationOrderResponse {
    private Long orderId;
    private double amount;
    private String currency;
    private String status;
    private String[] outcomes;
}
