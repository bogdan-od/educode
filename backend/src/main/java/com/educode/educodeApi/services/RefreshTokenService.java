package com.educode.educodeApi.services;

import com.educode.educodeApi.lazyinit.RefreshTokenInclude;
import com.educode.educodeApi.models.RefreshToken;
import com.educode.educodeApi.repositories.RefreshTokenRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.Set;

@Service
public class RefreshTokenService {
    @Autowired
    private RefreshTokenRepository refreshTokenRepository;
    @Autowired
    private LazyInitializerService lazyInitializerService;

    @Transactional(readOnly = true)
    public Optional<RefreshToken> findByToken(String token, Set<RefreshTokenInclude> includes) {
        var refreshToken = refreshTokenRepository.findByToken(token);
        lazyInitializerService.initialize(refreshToken.orElse(null), includes);
        return refreshToken;
    }
}
