package com.smartfleet.smartfleetbackend.Controller;

import com.smartfleet.smartfleetbackend.Service.UserService;
import com.smartfleet.smartfleetbackend.dto.LoginRequest;
import com.smartfleet.smartfleetbackend.dto.LoginResponse;
import com.smartfleet.smartfleetbackend.entity.User;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public List<User> getAllUsers() {
        return userService.getAllUsers();
    }

    @PostMapping
    public User addUser(
            @RequestBody User user,
            @RequestParam String roleName) {

        return userService.addUser(user, roleName);
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(
            @RequestBody LoginRequest request) {

        try {

            LoginResponse response = userService.login(request);

            return ResponseEntity.ok(response);

        } catch (RuntimeException e) {

            LoginResponse response = new LoginResponse();

            response.setSuccess(false);
            response.setMessage(e.getMessage());

            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .body(response);
        }
    }
}