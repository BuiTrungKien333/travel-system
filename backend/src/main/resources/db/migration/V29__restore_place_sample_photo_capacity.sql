ALTER TABLE places
    DROP CONSTRAINT ck_places_sample_photo_urls_count,
    ADD CONSTRAINT ck_places_sample_photo_urls_count
        CHECK (cardinality(sample_photo_urls) <= 8);
