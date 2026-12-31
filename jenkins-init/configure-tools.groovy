import jenkins.model.*
import hudson.model.*
import jenkins.plugins.nodejs.tools.*

def inst = Jenkins.getInstance()

// Configure JDK-21
def jdkDescriptor = inst.getDescriptorByType(JDK.DescriptorImpl.class)
def jdk = new JDK("JDK-21", "/opt/java/openjdk")
jdkDescriptor.setInstallations(jdk)

// Configure NodeJS-22 (auto-install)
def nodeDescriptor = inst.getDescriptorByType(NodeJSInstallation.DescriptorImpl.class)
if (nodeDescriptor != null) {
    def installer = new NodeJSInstaller("22.12.0", "", 100)
    def installSourceProperty = new hudson.tools.InstallSourceProperty([installer])
    def node = new NodeJSInstallation("NodeJS-22", "", [installSourceProperty])
    nodeDescriptor.setInstallations(node)
}

// Set Jenkins URL
def jlc = JenkinsLocationConfiguration.get()
jlc.setUrl("http://localhost:9090/")
jlc.save()

inst.save()
