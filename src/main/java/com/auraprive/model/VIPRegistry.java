package com.auraprive.model;

import com.auraprive.exception.ExclusiveAccessException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Bounded generic registry enforcing compile-time type safety and runtime clearance
 * verification across {@link SecuredEntity} implementations.
 *
 * @param <T> domain type implementing {@link SecuredEntity}
 */
public class VIPRegistry<T extends SecuredEntity> {

    private final List<T> verifiedEntities = new ArrayList<>();

    /**
     * Validates an entity's security clearance contract before admitting it to the registry.
     *
     * @param entity entity to verify and register
     * @throws ExclusiveAccessException if {@code entity} is null or fails {@link SecuredEntity#verifyAccess()}
     */
    public void register(T entity) throws ExclusiveAccessException {
        if (entity == null || !entity.verifyAccess()) {
            throw new ExclusiveAccessException(
                    "[AURA PRIVÉ SECURITY] Entity rejected by VIPRegistry: Invalid security clearance contract.");
        }
        verifiedEntities.add(entity);
    }

    /**
     * Returns an unmodifiable snapshot of all verified entities in this registry.
     *
     * @return unmodifiable list of verified entities
     */
    public List<T> getVerifiedEntities() {
        return Collections.unmodifiableList(verifiedEntities);
    }

    /**
     * Returns the count of verified entities currently registered.
     *
     * @return registered entity count
     */
    public int size() {
        return verifiedEntities.size();
    }
}