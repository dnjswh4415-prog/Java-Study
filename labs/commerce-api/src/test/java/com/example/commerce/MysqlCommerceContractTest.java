package com.example.commerce;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.test.context.ActiveProfiles;
import static org.junit.jupiter.api.Assertions.*;
@EnabledIfEnvironmentVariable(named="MYSQL_SMOKE",matches="true") @ActiveProfiles({"test","mysql"})
class MysqlCommerceContractTest extends CommerceContractTest{
 @Test void actualMysqlVersion(){String version=db.queryForObject("SELECT VERSION()",String.class);assertTrue(version.startsWith("8.4."),version);}
}
