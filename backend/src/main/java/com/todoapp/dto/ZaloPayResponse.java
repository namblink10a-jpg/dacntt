package com.todoapp.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class ZaloPayResponse {
    private String orderUrl;
    private String zpTransToken;
    private Integer returnCode;
    private String returnMessage;
}