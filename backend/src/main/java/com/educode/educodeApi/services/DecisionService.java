package com.educode.educodeApi.services;

import com.educode.educodeApi.models.Decision;
import com.educode.educodeApi.repositories.DecisionRepository;
import com.educode.educodeApi.services.base.BaseEntityService;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;

@Service
public class DecisionService implements BaseEntityService<Decision, Long> {
    private final DecisionRepository decisionRepository;
    private final LazyInitializerService lazyInitializerService;

    public DecisionService(DecisionRepository decisionRepository, LazyInitializerService lazyInitializerService) {
        this.decisionRepository = decisionRepository;
        this.lazyInitializerService = lazyInitializerService;
    }


    @Override
    public JpaRepository<Decision, Long> getRepository() {
        return decisionRepository;
    }

    @Override
    public LazyInitializerService getLazyInitializerService() {
        return lazyInitializerService;
    }
}
