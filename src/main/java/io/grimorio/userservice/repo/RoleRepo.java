package io.grimorio.userservice.repo;

import io.grimorio.userservice.domain.Role;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface RoleRepo extends MongoRepository<Role, String> {

    Role findByName(String name);

}
