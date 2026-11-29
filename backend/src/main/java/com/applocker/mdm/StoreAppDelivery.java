package com.applocker.mdm;

import com.applocker.enrollment.soap.XmlSupport;
import com.applocker.policy.ApplockerPolicyService;
import com.applocker.policy.PolicyCollection;
import com.applocker.service.DevicePolicyAssignmentService;
import com.applocker.service.MdmPolicyService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

@Service
public class StoreAppDelivery {

    private final MdmPolicyService policies;
    private final ApplockerPolicyService authored;
    private final DevicePolicyAssignmentService assignments;

    public StoreAppDelivery(
            MdmPolicyService policies,
            ApplockerPolicyService authored,
            DevicePolicyAssignmentService assignments) {
        this.policies = policies;
        this.authored = authored;
        this.assignments = assignments;
    }

    @Transactional(readOnly = true)
    public String commands(int firstCmdId, Set<String> existingGroupings, String windowsDeviceId) {
        StringBuilder xml = new StringBuilder();
        int cmdId = firstCmdId;
        var deviceGroups = assignments.deviceGroupIds(windowsDeviceId);
        for (MdmPolicyService.AssignedStorePolicy assigned : policies.assignedStorePoliciesForGroups(deviceGroups)) {
            Optional<PolicyCollection> collection = authored.enforcedStoreApps(assigned.applockerPolicyId());
            if (collection.isEmpty()) {
                continue;
            }
            String base = MdmCatalog.APPLOCKER_BASE + "/ApplicationLaunchRestrictions/" + assigned.grouping();
            String grouping = assigned.grouping().toString().toLowerCase(Locale.ROOT);
            if (!existingGroupings.contains(grouping)) {
                xml.append(add(cmdId++, base));
                xml.append(add(cmdId++, base + "/StoreApps"));
            }
            xml.append(replace(cmdId++, base + "/StoreApps/EnforcementMode", collection.get().enforcementMode()));
            xml.append(replace(cmdId++, base + "/StoreApps/Policy", collection.get().xml()));
        }
        return xml.toString();
    }

    @Transactional(readOnly = true)
    public List<java.util.UUID> assignedPolicyIds(String windowsDeviceId) {
        return policies.assignedStorePoliciesForGroups(assignments.deviceGroupIds(windowsDeviceId)).stream()
                .map(MdmPolicyService.AssignedStorePolicy::applockerPolicyId)
                .toList();
    }

    private static String add(int cmdId, String locUri) {
        return """
                  <Add>
                    <CmdID>%d</CmdID>
                    <Item>
                      <Target><LocURI>%s</LocURI></Target>
                    </Item>
                  </Add>
                """.formatted(cmdId, locUri);
    }

    private static String replace(int cmdId, String locUri, String data) {
        return """
                  <Replace>
                    <CmdID>%d</CmdID>
                    <Item>
                      <Target><LocURI>%s</LocURI></Target>
                      <Meta><Format xmlns="syncml:metinf">chr</Format></Meta>
                      <Data>""".formatted(cmdId, locUri) + XmlSupport.xml(data) + """
                </Data>
                    </Item>
                  </Replace>
                """;
    }
}
