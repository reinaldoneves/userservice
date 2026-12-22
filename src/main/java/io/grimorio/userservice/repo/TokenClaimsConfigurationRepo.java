package io.grimorio.userservice.repo;

import io.grimorio.userservice.domain.TokenClaimsConfiguration;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface TokenClaimsConfigurationRepo
        extends MongoRepository<TokenClaimsConfiguration, String> {
}
