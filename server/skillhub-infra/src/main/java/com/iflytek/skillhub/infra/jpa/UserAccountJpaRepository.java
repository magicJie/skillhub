package com.iflytek.skillhub.infra.jpa;

import com.iflytek.skillhub.domain.user.UserAccount;
import com.iflytek.skillhub.domain.user.UserAccountRepository;
import com.iflytek.skillhub.domain.user.UserStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

/**
 * JPA-backed user-account repository that provides filtered admin search over account records.
 */
@Repository
public interface UserAccountJpaRepository
        extends JpaRepository<UserAccount, String>, JpaSpecificationExecutor<UserAccount>, UserAccountRepository {

    @Override
    default Page<UserAccount> search(String keyword, UserStatus status, Pageable pageable) {
        if (!StringUtils.hasText(keyword)) {
            return status == null ? findAll(pageable) : findByStatus(status, pageable);
        }
        return searchByKeyword(keyword.trim(), status, pageable);
    }

    Page<UserAccount> findByStatus(UserStatus status, Pageable pageable);

    @Query("""
        SELECT u
        FROM UserAccount u
        WHERE (:status IS NULL OR u.status = :status)
          AND (
            lower(u.displayName) LIKE lower(concat('%', :keyword, '%'))
            OR lower(coalesce(u.email, '')) LIKE lower(concat('%', :keyword, '%'))
            OR lower(u.id) LIKE lower(concat('%', :keyword, '%'))
          )
        """)
    Page<UserAccount> searchByKeyword(@Param("keyword") String keyword,
                                      @Param("status") UserStatus status,
                                      Pageable pageable);
}
