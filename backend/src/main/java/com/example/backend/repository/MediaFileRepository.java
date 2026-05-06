package com.example.backend.repository;

import com.example.backend.model.MediaFile;
import com.example.backend.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MediaFileRepository extends JpaRepository<MediaFile, Long> {
    List<MediaFile> findByUserOrderByUploadDateDesc(User user);
}
