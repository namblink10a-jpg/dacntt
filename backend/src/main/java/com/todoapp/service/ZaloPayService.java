package com.todoapp.service;

import com.todoapp.config.ZaloPayConfig;
import com.todoapp.dto.ZaloPayRequest;
import com.todoapp.dto.ZaloPayResponse;
import org.apache.commons.codec.digest.HmacAlgorithms;
import org.apache.commons.codec.digest.HmacUtils;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import java.text.SimpleDateFormat;
import java.util.*;

@Service
public class ZaloPayService {

    @Autowired
    private ZaloPayConfig zaloPayConfig;

    public ZaloPayResponse createOrder(ZaloPayRequest request) throws Exception {
        // 1. Định dạng ID giao dịch: yymmdd_timestamp
        String appTransId = new SimpleDateFormat("yyMMdd").format(new Date()) + "_" + System.currentTimeMillis();
        
        // 2. Các giá trị bắt buộc phải là chuỗi JSON chính xác để tính MAC
        String embedData = "{}"; 
        String item = "[]";
        String appTime = String.valueOf(System.currentTimeMillis());
        String amount = String.valueOf(request.getAmount());

        // 3. Tạo mã MAC (Thứ tự cực kỳ quan trọng: app_id|app_trans_id|app_user|amount|app_time|embed_data|item)
        String data = zaloPayConfig.getAppid() + "|" + 
                      appTransId + "|" + 
                      request.getUserId() + "|" + 
                      amount + "|" + 
                      appTime + "|" + 
                      embedData + "|" + 
                      item;
        
        String mac = new HmacUtils(HmacAlgorithms.HMAC_SHA_256, zaloPayConfig.getKey1()).hmacHex(data);

        // 4. Tạo Body gửi đi (ZaloPay V2 yêu cầu app_id và amount là số, các trường khác là chuỗi)
        Map<String, Object> order = new HashMap<>();
        order.put("app_id", Integer.parseInt(zaloPayConfig.getAppid()));
        order.put("app_trans_id", appTransId);
        order.put("app_time", Long.parseLong(appTime));
        order.put("app_user", request.getUserId());
        order.put("amount", request.getAmount()); // DTO phải là Long
        order.put("description", request.getDescription());
        order.put("bank_code", "");
        order.put("item", item);
        order.put("embed_data", embedData);
        order.put("callback_url", "https://membranous-tish-unstatic.ngrok-free.dev/api/v1/payment/callback");
        order.put("mac", mac);

        // 5. Gọi API
        WebClient webClient = WebClient.create();
        String response = webClient.post()
                .uri(zaloPayConfig.getEndpoint())
                .bodyValue(order)
                .retrieve()
                .bodyToMono(String.class)
                .block();

        System.out.println("DEBUG ZaloPay Response: " + response);

        JSONObject result = new JSONObject(response);
        return new ZaloPayResponse(
                result.optString("order_url", ""),
                result.optString("zp_trans_token", ""),
                result.optInt("return_code", -1),
                result.optString("return_message", "Unknown error")
        );
    }
}