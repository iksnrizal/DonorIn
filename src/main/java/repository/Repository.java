package repository;

import java.util.List;
import java.util.Optional;

/** Kontrak repository generik untuk entitas. */
public interface Repository<T> {
    T save(T entitas);
    Optional<T> findById(String id);
    List<T> findAll();
    void delete(String id);
}
