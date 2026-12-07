package demo.eval;

import akka.javasdk.DependencyProvider;
import akka.javasdk.ServiceSetup;
import akka.javasdk.annotations.Setup;
import demo.eval.application.InMemoryPolicyService;
import demo.eval.application.PolicyService;

@Setup
public class Bootstrap implements ServiceSetup {

  @Override
  public DependencyProvider createDependencyProvider() {
    var policies = new InMemoryPolicyService();
    return new DependencyProvider() {
      @SuppressWarnings("unchecked")
      @Override
      public <T> T getDependency(Class<T> type) {
        if (type == PolicyService.class) return (T) policies;
        throw new IllegalArgumentException("no such dependency: " + type);
      }
    };
  }
}
