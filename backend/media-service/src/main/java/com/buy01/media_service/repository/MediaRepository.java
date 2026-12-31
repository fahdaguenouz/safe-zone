package com.buy01.media_service.repository;

import com.buy01.media_service.model.MediaModel;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface MediaRepository extends MongoRepository<MediaModel, String> {
}
