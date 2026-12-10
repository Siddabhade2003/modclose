package com.example.dpd1;

import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.env.*;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.transaction.support.TransactionTemplate;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="DPD1_TEST_URL",matches=".*")
class MySqlIntegrationTest {
    Path root;
    @Test void correctedContentReusesFileRowAndReplacesOnlyItsAccounts() throws Exception {
        root=Files.createTempDirectory(Path.of("target"),"filename-test-");
        String url=System.getenv("DPD1_TEST_URL");
        if(!url.matches("jdbc:mysql://[^/]+/dpd1_name_columns_test(\\?.*)?")) throw new IllegalArgumentException("Disposable dpd1_name_columns_test database required");
        var ds=new DriverManagerDataSource(url,"root","");
        new ResourceDatabasePopulator(new ClassPathResource("schema.sql")).execute(ds);
        new ResourceDatabasePopulator(new ClassPathResource("file-status-schema.sql")).execute(ds);
        var j=new JdbcTemplate(ds);
        for(String t:List.of("dpd1_account_file","dpd1_account","dpd1_batch_failure","dpd1_reject","dpd1_batch","file_status")) j.update("DELETE FROM "+t);
        var env=new StandardEnvironment();
        env.getPropertySources().addFirst(new MapPropertySource("test",Map.of("dpd1.root",root.toString(),"dpd1.quiet-ms","0","dpd1.batch-attempts","1")));
        var poller=new Dpd1Poller(j,ds,new Dpd1Store(j,new TransactionTemplate(new DataSourceTransactionManager(ds))),new Dpd1Metrics(new SimpleMeterRegistry()),env);
        String name="08DPD1TEST.06112026";
        Path file=root.resolve("inbox/"+name);
        Files.writeString(file,"BOID invalid\n");
        for(int i=0;i<4;i++) poller.poll();
        assertEquals(1,j.queryForObject("SELECT COUNT(*) FROM file_status WHERE reference_no=1",Integer.class));
        Map<String,Object> before=j.queryForMap("SELECT file_name,created_at,ingest_order FROM file_status WHERE reference_no=1");
        assertEquals(name,before.get("file_name"));
        assertEquals(3L,j.queryForObject("SELECT retry_count FROM file_status WHERE reference_no=1",Long.class));
        assertEquals("RETRY",j.queryForObject("SELECT status FROM file_status WHERE reference_no=1",String.class));
        assertTrue(Files.exists(file));
        assertEquals("RETRY",j.queryForObject("SELECT status FROM file_status WHERE reference_no=1 AND file_name=?",String.class,name));
        assertEquals(4L,j.queryForObject("SELECT attempts FROM file_status WHERE reference_no=1 AND file_name=?",Long.class,name));
        Files.writeString(file,record("1200000000000001","first")+record("1200000000000002","remove-me"));
        poller.poll();
        assertEquals("COMPLETED",j.queryForObject("SELECT status FROM file_status WHERE reference_no=1",String.class));
        assertEquals(before,j.queryForMap("SELECT file_name,created_at,ingest_order FROM file_status WHERE reference_no=1"));
        assertEquals(0,j.queryForObject("SELECT COUNT(*) FROM dpd1_reject",Integer.class));
        assertEquals(2,j.queryForObject("SELECT COUNT(*) FROM dpd1_account",Integer.class));
        Path archive=root.resolve("processed/08DPD1TEST-processed.06112026");
        assertTrue(Files.exists(archive)); assertFalse(Files.exists(file));
        assertEquals("COMPLETED",j.queryForObject("SELECT status FROM file_status WHERE reference_no=1 AND file_name=?",String.class,name));
        assertEquals(2L,j.queryForObject("SELECT total_records FROM file_status WHERE reference_no=1 AND file_name=?",Long.class,name));
        // A second file containing the same BOID remains independent.
        Path other=root.resolve("inbox/08DPD1TEST.07112026");
        Files.writeString(other,record("1200000000000001","other-file"));poller.poll();
        Files.writeString(file,record("1200000000000001","corrected"));poller.poll();
        assertEquals(2,j.queryForObject("SELECT COUNT(*) FROM file_status WHERE reference_no=1",Integer.class));
        assertEquals(2,j.queryForObject("SELECT COUNT(*) FROM dpd1_account",Integer.class));
        assertEquals(2,j.queryForObject("SELECT COUNT(*) FROM dpd1_account_file",Integer.class));
        String path="$.\""+Dpd1Store.fieldKey("1","0001","C1")+"\".new_value";
        assertEquals("corrected",j.queryForObject("SELECT JSON_UNQUOTE(JSON_EXTRACT(data,?)) FROM dpd1_account WHERE file_name=?",String.class,path,name));
        assertEquals("other-file",j.queryForObject("SELECT JSON_UNQUOTE(JSON_EXTRACT(data,?)) FROM dpd1_account WHERE file_name=?",String.class,path,"08DPD1TEST.07112026"));
        assertEquals(0,j.queryForObject("SELECT COUNT(*) FROM dpd1_account WHERE boid='1200000000000002'",Integer.class));
        assertEquals(6L,j.queryForObject("SELECT attempts FROM file_status WHERE reference_no=1 AND file_name=?",Long.class,name));
        assertEquals(5L,j.queryForObject("SELECT retry_count FROM file_status WHERE reference_no=1 AND file_name=?",Long.class,name));
        assertEquals(record("1200000000000001","corrected"),Files.readString(archive));
        assertFalse(Files.exists(root.resolve("failed")));
    }
    private static String record(String boid,String value) { return "BOID "+boid+"\n1~0001~C1~Label~old~"+value+"\n"; }
}
