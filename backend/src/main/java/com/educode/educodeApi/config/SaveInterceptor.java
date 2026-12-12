package com.educode.educodeApi.config;

import com.educode.educodeApi.models.BeforeRealUpdate;
import jakarta.persistence.EntityManager;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.data.domain.Persistable;
import org.springframework.stereotype.Component;

@Aspect
@Component
public class SaveInterceptor {

    private final EntityManager em;

    public SaveInterceptor(EntityManager em) { this.em = em; }

//    @Around("execution(* org.springframework.data.repository.CrudRepository+.save(..))")
//    public Object aroundRepoSave(ProceedingJoinPoint pjp) throws Throwable {
//        Object arg = pjp.getArgs()[0];
//
//        boolean isUpdate = isLikelyUpdate(arg);
//        if (isUpdate) callPreIfNeeded(arg);
//
//        return pjp.proceed();
//    }

    @Around("execution(* jakarta.persistence.EntityManager.merge(..))")
    public Object aroundMerge(ProceedingJoinPoint pjp) throws Throwable {
        Object arg = pjp.getArgs()[0];
        // Для merge логічніше викликати на повернутому managed-екземплярі,
        // але якщо логіка preRealUpdate не залежить від managed-статусу — можна раніше.
        boolean isUpdate = isLikelyUpdate(arg);
        if (isUpdate) callPreIfNeeded(arg);
        return pjp.proceed();
    }

    private boolean isLikelyUpdate(Object entity) {
        if (entity == null) return false;

        if (entity instanceof Persistable<?> p) {
            return !p.isNew();
        }

        Object id = em.getEntityManagerFactory().getPersistenceUnitUtil().getIdentifier(entity);
        if (id == null) {
            return false;
        }

        Class<?> entityClass = getRealClass(entity);

        if (em.contains(entity)) return true;

        try {
            Object found = em.find(entityClass, id);
            return found != null;
        } catch (IllegalArgumentException ex) {
            // на всякий випадок — якщо find не підтримує такий клас, вважаємо update=false
            return false;
        }
    }

    private Class<?> getRealClass(Object entity) {
        // Hibernate proxies: намагаємось розгорнути, але на загальному рівні беремо клас
        return entity.getClass();
    }

    private void callPreIfNeeded(Object entity) {
        if (entity instanceof BeforeRealUpdate up) {
            try { up.preRealUpdate(); }
            catch (Exception ex) { System.err.println("preRealUpdate error: " + ex); }
        }
    }
}
