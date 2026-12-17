package com.routealert.interfaces;

import java.util.List;
import java.util.Optional;

/**
 * Generic CRUD repository contract implemented by JDBC DAO classes.
 *
 * @param <T>  Domain model type
 * @param <ID> Primary key identifier type
 */
public interface CrudRepository<T, ID> {

    T save(T entity);

    Optional<T> findById(ID id);

    List<T> findAll();

    boolean update(T entity);

    boolean deleteById(ID id);
}
