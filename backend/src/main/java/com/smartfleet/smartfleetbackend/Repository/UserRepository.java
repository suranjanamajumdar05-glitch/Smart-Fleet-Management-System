package com.smartfleet.smartfleetbackend.Repository;

import com.smartfleet.smartfleetbackend.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {
}
