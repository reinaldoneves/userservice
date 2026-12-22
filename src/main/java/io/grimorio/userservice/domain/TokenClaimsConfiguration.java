package io.grimorio.userservice.domain;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.ArrayList;
import java.util.List;

@Document(collection = "token_claims_configurations")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class TokenClaimsConfiguration {

    @Id
    private String clientId;
    private List<String> claims = new ArrayList<>();
}
