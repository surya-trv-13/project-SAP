package com.restaurent.restro.dto;

import lombok.Data;

import java.util.Set;
@Data
public class AuthResponse {

    private String accessToken;
    private String refreshToken;
    private String tokenType;
    private long accessTokenExpiresIn;
    private long refreshTokenExpiresIn;
    private String sessionId;
    //private String username;
    //private Set<String> roles;

}
