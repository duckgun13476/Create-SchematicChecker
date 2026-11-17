package com.Pink_Cats.createschematicchecker.echo;

import com.pinkcats.torque.layer.net.minecraft.commands.CommandAction;
import com.pinkcats.torque.layer.net.minecraft.commands.CommandArgumentsAction;
import com.pinkcats.torque.layer.net.minecraft.commands.CommandNode;
import com.pinkcats.torque.layer.net.minecraft.commands.CommandRegistrar;
import java.util.LinkedHashMap;
import java.util.Map;

/** Verifies the real CSC registration tree through the TorqueAPI contract. */
public final class CscScanCommandRegistrationTest {
    public static void main(String[] args) {
        Registrar registrar = new Registrar();
        CscCommands.register(registrar);
        Node root = registrar.root;
        if (root == null || !"csc".equals(root.name) || root.permission != 4)
            throw new AssertionError("scanner root lacks level-4 permission");
        Node scan = root.child("scan");
        if (!scan.child("start").child("$path").argumentAction)
            throw new AssertionError("path argument is not registered");
        if (!scan.child("startall").child("$path").argumentAction)
            throw new AssertionError("full scan path argument is not registered");
        if (!scan.child("ack").child("$hash").argumentAction || !scan.child("detail").child("$hash").argumentAction)
            throw new AssertionError("hash argument is not registered");
        if (!scan.child("status").action || !scan.child("stop").action)
            throw new AssertionError("status or stop is not registered");
        System.out.println("CSC_SCAN_COMMAND_REGISTRATION_TEST_PASS");
    }

    private static final class Registrar implements CommandRegistrar {
        Node root;
        public CommandNode literal(String name) { return new Node(name); }
        public CommandNode stringArgument(String name) { return new Node("$" + name); }
        public void register(CommandNode node) { root = (Node) node; }
    }

    private static final class Node implements CommandNode {
        final String name;
        final Map<String, Node> children = new LinkedHashMap<>();
        int permission = -1;
        boolean action;
        boolean argumentAction;
        Node(String name) { this.name = name; }
        public CommandNode requiresPermission(int level) { permission = level; return this; }
        public CommandNode executes(CommandAction callback) { action = callback != null; return this; }
        public CommandNode executesWithArguments(CommandArgumentsAction callback) { argumentAction = callback != null; return this; }
        public CommandNode then(CommandNode child) {
            Node node = (Node) child;
            if (children.put(node.name, node) != null) throw new AssertionError("duplicate node: " + node.name);
            return this;
        }
        Node child(String name) {
            Node result = children.get(name);
            if (result == null) throw new AssertionError("missing node: " + name);
            return result;
        }
    }
}
