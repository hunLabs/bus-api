package com.example.firstproject.repository;

import com.example.firstproject.entity.Bus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

public interface BusRepository extends JpaRepository<Bus, Long> {

    // 캐시 조회용 (이름 + 날짜로 정렬 조회)
    List<Bus> findAllByDepPlaceAndArrPlaceAndDepDateOrderByDepTime(
            String depPlace, String arrPlace, LocalDate depDate);

    // 업서트(중복 키 확인)용
    Optional<Bus> findByDepPlaceAndArrPlaceAndDepDateAndDepTime(
            String depPlace, String arrPlace, LocalDate depDate, LocalTime depTime);
}
