USE `secmark-modclose`;
SELECT table_name FROM information_schema.tables WHERE table_schema=DATABASE()
 AND table_name IN ('nominee_registry_file','ddpi_registry_file');
SELECT r.id AS registry_id,r.reference_no,r.file_name,r.total_records,s.status,s.processed_records,
 COUNT(d.id) AS saved_records,
 CASE WHEN r.total_records=COUNT(d.id) AND r.total_records=s.processed_records AND s.status='COMPLETED' THEN 'MATCHED' ELSE 'CHECK' END AS verification
FROM file_registry r LEFT JOIN file_status s ON s.reference_no=r.reference_no AND s.file_name=CONVERT(r.file_name USING utf8mb4) COLLATE utf8mb4_bin
LEFT JOIN file_data_records d ON d.file_registry_id=r.id
WHERE r.reference_no IN (3,4)
GROUP BY r.id,r.reference_no,r.file_name,r.total_records,s.status,s.processed_records ORDER BY r.reference_no,r.id;
