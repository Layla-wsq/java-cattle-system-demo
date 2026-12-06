package com.chmsts.repository;

import com.chmsts.entity.Merchant;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MerchantRepository extends JpaRepository<Merchant, Long> {

    Optional<Merchant> findByCode(String code);

    List<Merchant> findAllByOrderByCodeAsc();

    boolean existsByCode(String code);
}
