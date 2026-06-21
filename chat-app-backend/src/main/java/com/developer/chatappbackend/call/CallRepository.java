package com.developer.chatappbackend.call;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface CallRepository extends JpaRepository<Call, UUID> {
}
