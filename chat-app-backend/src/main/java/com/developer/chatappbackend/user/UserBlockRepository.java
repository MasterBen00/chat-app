package com.developer.chatappbackend.user;

import com.developer.chatappbackend.user.entity.UserBlock;
import com.developer.chatappbackend.user.entity.UserBlockId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface UserBlockRepository extends JpaRepository<UserBlock, UserBlockId> {

    boolean existsByBlockerIdAndBlockedId(UUID blockerId, UUID blockedId);

    void deleteByBlockerIdAndBlockedId(UUID blockerId, UUID blockedId);

    List<UserBlock> findByBlockerId(UUID blockerId);

    /** True if either user has blocked the other (used to gate messaging). */
    @Query("""
            select count(b) > 0 from UserBlock b
            where (b.blockerId = :a and b.blockedId = :b)
               or (b.blockerId = :b and b.blockedId = :a)
            """)
    boolean blockExistsBetween(@Param("a") UUID a, @Param("b") UUID b);
}
