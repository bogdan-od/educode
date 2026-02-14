package com.educode.educodeApi.services;

import com.educode.educodeApi.repositories.RoleRepository;
import org.springframework.stereotype.Service;

@Service
public class PermissionService {

    private final RoleRepository roleRepository;
    private final LazyInitializerService lazyInitializerService;

    public PermissionService(RoleRepository roleRepository, LazyInitializerService lazyInitializerService) {
        this.roleRepository = roleRepository;
        this.lazyInitializerService = lazyInitializerService;
    }

}
