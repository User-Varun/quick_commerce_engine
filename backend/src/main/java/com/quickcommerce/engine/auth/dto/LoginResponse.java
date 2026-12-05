package com.quickcommerce.engine.auth.dto;

import com.quickcommerce.engine.user.model.User;
import lombok.Data;
import lombok.RequiredArgsConstructor;

@Data
public class LoginResponse {
     private String username;
     private String email;
     private String accessToken;

     public LoginResponse(String username , String email, String accessToken){
          this.accessToken = accessToken;
          this.email = email;
          this.username = username;
          // cart info , order info , address info
     }
}
