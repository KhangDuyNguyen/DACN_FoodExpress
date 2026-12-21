package vn.hutech.fooddelivery.deploy;
import org.testcontainers.containers.MySQLContainer;
import com.github.dockerjava.api.model.ExposedPort;
import com.github.dockerjava.api.model.PortBinding;
import com.github.dockerjava.api.model.Ports;
/** Only test transport changes; assertions/fixtures stay unchanged. */
public final class DeployTestMySql extends MySQLContainer<DeployTestMySql> {
 public DeployTestMySql() { super("mysql:8.4"); }
 @Override protected void configure() {
  super.configure();
  withCreateContainerCmdModifier(command -> command.getHostConfig().withPortBindings(
   new PortBinding(Ports.Binding.bindIp("127.0.0.1"), ExposedPort.tcp(3306))));
 }
}
