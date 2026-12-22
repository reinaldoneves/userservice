package io.grimorio.userservice.domain;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.Valid;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.DBRef;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.ArrayList;
import java.util.Collection;

/***
 *
 * @author reinaldo_neves@hotmail.com
 * @since 06.09.2022
 */
@Document(collection = "users")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class User {

    @Id
    private String id;
    @NotBlank(message = "must not be blank")
    private String name;
    @NotBlank(message = "must not be blank")
    @Pattern(
            regexp = "^(?!([A-Za-z0-9])\\1{2,}$)[A-Za-z0-9][A-Za-z0-9._-]{2,31}$",
            message = "must be 3 to 32 characters using letters, numbers, '.', '_' or '-' "
                    + "and cannot consist of one repeated character")
    private String username;
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @NotBlank(message = "must not be blank")
    private String password;
    @DBRef
    private Collection<Role> roles = new ArrayList<>();
    @Valid
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private ClientDetails clientDetails;

    public User(String id, String name, String username, String password, Collection<Role> roles) {
        this(id, name, username, password, roles, null);
    }

}
