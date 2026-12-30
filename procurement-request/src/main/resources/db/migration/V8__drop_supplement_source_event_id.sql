ALTER TABLE supplement_request
  DROP INDEX uk_sr_source_event,
  DROP COLUMN source_event_id;
