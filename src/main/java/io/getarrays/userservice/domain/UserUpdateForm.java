package io.getarrays.userservice.domain;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
public class UserUpdateForm {

    private String name;
    private String password;
    private List<String> roles;
}
