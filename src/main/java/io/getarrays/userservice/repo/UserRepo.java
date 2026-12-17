package io.getarrays.userservice.repo;

import io.getarrays.userservice.domain.User;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface UserRepo extends MongoRepository<User, String> {

    User findByUsername(String username);

}
