package com.quickcommerce.engine.auth.dto;

import com.quickcommerce.engine.user.model.User;
import lombok.Data;
import lombok.RequiredArgsConstructor;

public record LoginResponse (User user , String accessToken){};
