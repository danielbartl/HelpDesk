package dev.sivalabs.helpdesk.users.boundary;

import dev.sivalabs.helpdesk.users.entity.SecurityUser;
import dev.sivalabs.helpdesk.users.entity.UserEntity;
import dev.sivalabs.helpdesk.users.entity.UserRepository;
import org.jspecify.annotations.NonNull;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Component;

@Component
class UserDetailsLookup implements UserDetailsService {
    private final UserRepository userRepository;

    UserDetailsLookup(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public @NonNull UserDetails loadUserByUsername(@NonNull String userName) {
        return userRepository
                .findByEmailIgnoreCase(userName)
                .map(this::toSecurityUser)
                .orElseThrow(() -> new UsernameNotFoundException("Email " + userName + " not found"));
    }

    private SecurityUser toSecurityUser(UserEntity user) {
        return new SecurityUser(
                user.getId(), user.getName(), user.getEmail(), user.getPassword(), user.getRole(), user.isActive());
    }
}
