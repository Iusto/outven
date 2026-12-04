package com.example.outven.controller;

import com.example.outven.dto.MemberUpdateDTO;
import com.example.outven.service.AdminMemberService;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/admin")
public class AdminController {
    private final AdminMemberService members;

    public AdminController(AdminMemberService members) {
        this.members = members;
    }

    @GetMapping("/manage")
    public String managePage(Model model) {
        model.addAttribute("memberList", members.listMembers());
        return "admin/adminMemberManage";
    }

    @PostMapping("/update-level-exp")
    public String updateLevelExp(@RequestParam(defaultValue = "") List<String> checkedIds,
                                 @RequestParam Map<String, String> fields) {
        List<MemberUpdateDTO> updates = new ArrayList<>();
        for (String id : checkedIds) {
            MemberUpdateDTO update = new MemberUpdateDTO();
            update.setMemberId(id);
            update.setLevel(Integer.valueOf(fields.get("level[" + id + "]")));
            update.setExp(Integer.valueOf(fields.get("exp[" + id + "]")));
            updates.add(update);
        }
        members.updateLevels(updates);
        return "redirect:/admin/manage";
    }

    @PostMapping("/update-role")
    public String updateRole(@RequestParam Map<String, String> fields) {
        members.updateRoles(memberChanges(fields, "role"));
        return "redirect:/admin/manage";
    }

    @PostMapping("/update-blacklist")
    public String updateBlacklist(@RequestParam Map<String, String> fields) {
        members.updateBlacklist(memberChanges(fields, "blacklist"));
        return "redirect:/admin/manage";
    }

    private Map<String, String> memberChanges(Map<String, String> fields, String fieldName) {
        if (fields.containsKey("memberId") && fields.containsKey(fieldName)) {
            return Map.of(fields.get("memberId"), fields.get(fieldName));
        }
        // Existing bulk forms post each target as [memberId].
        Map<String, String> changes = new LinkedHashMap<>();
        fields.forEach((key, value) -> {
            if (!"_csrf".equals(key)) {
                String id = key.startsWith("[") && key.endsWith("]") ? key.substring(1, key.length() - 1) : key;
                changes.put(id, value);
            }
        });
        return changes;
    }

    @PostMapping("/updateMembers")
    public ResponseEntity<Void> updateMembers(@RequestBody List<MemberUpdateDTO> updates) {
        members.updateLevels(updates);
        return ResponseEntity.noContent().build();
    }
}
