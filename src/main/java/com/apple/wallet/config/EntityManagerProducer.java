package com.apple.wallet.config;

import javax.enterprise.context.ApplicationScoped;
import javax.enterprise.inject.Produces;
import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;

/**
 * CDI producer for EntityManager.
 * Provides injectable EntityManager instances.
 */
@ApplicationScoped
public class EntityManagerProducer {

    @PersistenceContext(unitName = "apple-wallet-pu")
    private EntityManager entityManager;

    /**
     * Produces an EntityManager for CDI injection.
     *
     * @return the EntityManager instance
     */
    @Produces
    public EntityManager getEntityManager() {
        return entityManager;
    }
}
