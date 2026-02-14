package com.educode.educodeApi.services;

import com.educode.educodeApi.lazyinit.AccessTokenInclude;
import com.educode.educodeApi.models.AccessToken;
import com.educode.educodeApi.repositories.AccessTokenRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.Set;

@Service
public class AccessTokenService {
    @Autowired
    private AccessTokenRepository accessTokenRepository;
    @Autowired
    private LazyInitializerService lazyInitializerService;

    @Transactional(readOnly = true)
    public Optional<AccessToken> findByToken(String token, Set<AccessTokenInclude> includes) {
        var accessToken = accessTokenRepository.findByToken(token);
        lazyInitializerService.initialize(accessToken.orElse(null), includes);
        return accessToken;
    }
}
