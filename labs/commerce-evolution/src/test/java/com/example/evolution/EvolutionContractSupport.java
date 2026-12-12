package com.example.evolution;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.junit.jupiter.api.BeforeEach;
import javax.sql.DataSource;
import static org.junit.jupiter.api.Assertions.*;
@SpringBootTest @AutoConfigureMockMvc
abstract class EvolutionContractSupport {
 @Autowired MockMvc mvc;
 @Autowired DataSource dataSource;
 static final boolean JUDGE="true".equals(System.getenv("EVOLUTION_JUDGE_MYSQL"));
 static final boolean MYSQL="true".equals(System.getenv("EVOLUTION_MYSQL"));
 @DynamicPropertySource static void database(DynamicPropertyRegistry r){
  r.add("spring.datasource.url",()->MYSQL?(JUDGE?"jdbc:mysql://127.0.0.1:3306/springlab?sslMode=DISABLED&allowPublicKeyRetrieval=true":"jdbc:mysql://127.0.0.1:33317/evolution_training"):"jdbc:h2:mem:evolution-contract;DB_CLOSE_DELAY=-1");
  r.add("spring.datasource.username",()->MYSQL?(JUDGE?"learner":"evolution"):"sa");
  r.add("spring.datasource.password",()->MYSQL?(JUDGE?System.getenv("SPRING_DATASOURCE_PASSWORD"):"evolution-local-only"):"");
  r.add("spring.jpa.hibernate.ddl-auto",()->"create-drop");
 }
 @BeforeEach void confirmEngine()throws Exception{
  try(var connection=dataSource.getConnection()){
   assertEquals(MYSQL?"MySQL":"H2",connection.getMetaData().getDatabaseProductName());
   if(MYSQL)assertEquals(JUDGE?"springlab":"evolution_training",connection.getCatalog());
  }
 }
}
