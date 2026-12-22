package io.grimorio.userservice.repo;

import io.grimorio.userservice.domain.User;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface UserRepo extends MongoRepository<User, String> {

    User findByUsername(String username);

    boolean existsByUsername(String username);

}
