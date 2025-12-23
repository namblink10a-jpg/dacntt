package com.todoapp.controller;

import com.todoapp.config.ZaloPayConfig;
import com.todoapp.dto.ZaloPayRequest;
import com.todoapp.dto.ZaloPayResponse;
import com.todoapp.model.User;
import com.todoapp.repository.UserRepository;
import com.todoapp.service.ZaloPayService;
import org.apache.commons.codec.digest.HmacAlgorithms;
import org.apache.commons.codec.digest.HmacUtils;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.logging.Logger;

@RestController
@RequestMapping("/api/v1/payment")
@CrossOrigin(origins = "http://localhost:5173", allowCredentials = "true")
public class PaymentController {

    private static final Logger logger = Logger.getLogger(PaymentController.class.getName());

    @Autowired
    private ZaloPayService zaloPayService;

    @Autowired
    private ZaloPayConfig zaloPayConfig;

    @Autowired
    private UserRepository userRepository;

    // 1. Endpoint tạo đơn hàng
    @PostMapping("/create")
    public ResponseEntity<ZaloPayResponse> createOrder(@RequestBody ZaloPayRequest request) {
        try {
            ZaloPayResponse response = zaloPayService.createOrder(request);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.internalServerError().build();
        }
    }

    // 2. Endpoint nhận phản hồi từ ZaloPay (Callback)
    @PostMapping("/callback")
    public String callback(@RequestBody String jsonStr) {
        JSONObject result = new JSONObject();
        try {
            JSONObject cbData = new JSONObject(jsonStr);
            String dataStr = cbData.getString("data");
            String reqMac = cbData.getString("mac");

            // Kiểm tra chữ ký từ ZaloPay gửi sang để đảm bảo an toàn
            String mac = new HmacUtils(HmacAlgorithms.HMAC_SHA_256, zaloPayConfig.getKey2()).hmacHex(dataStr);

            if (!reqMac.equals(mac)) {
                // Chữ ký không khớp (có ai đó giả mạo ZaloPay)
                result.put("return_code", -1);
                result.put("return_message", "mac not equal");
            } else {
                // Thanh toán thành công, xử lý cập nhật Premium
                JSONObject data = new JSONObject(dataStr);
                logger.info("Payment success for order: " + data.getString("app_trans_id"));

                // Lấy thông tin người dùng (app_user) từ dữ liệu ZaloPay gửi về
                String userId = data.getString("app_user");
                
                // CẬP NHẬT TRẠNG THÁI PREMIUM TRONG DB
                User user = userRepository.findById(userId).orElse(null);
                if (user != null) {
                    user.setIsPremium(true);
                    userRepository.save(user);
                    logger.info("User " + userId + " is now Premium!");
                }

                result.put("return_code", 1);
                result.put("return_message", "success");
            }
        } catch (Exception e) {
            result.put("return_code", 0); // ZaloPay sẽ gọi lại callback này nếu trả về 0
            result.put("return_message", e.getMessage());
        }

        return result.toString();
    }
}