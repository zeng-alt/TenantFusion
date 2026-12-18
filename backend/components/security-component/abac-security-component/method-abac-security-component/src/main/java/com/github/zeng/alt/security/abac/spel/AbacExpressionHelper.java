package com.github.zeng.alt.security.abac.spel;

import org.springframework.expression.spel.SpelNode;
import org.springframework.expression.spel.ast.CompoundExpression;
import org.springframework.expression.spel.ast.Indexer;
import org.springframework.expression.spel.ast.Literal;
import org.springframework.expression.spel.ast.MethodReference;
import org.springframework.expression.spel.ast.PropertyOrFieldReference;
import org.springframework.expression.spel.ast.VariableReference;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;

/**
 * 校验数据表达式节点并收集静态属性路径，供运行期和工作台共用。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
final class AbacExpressionHelper {
    private static final Set<String> ROOTS = Set.of("principal", "resource", "env",
            "authentication", "tenant", "permission", "returnObject", "permitAll", "denyAll");
    private static final Set<String> OPERATORS = Set.of("OpAnd", "OpOr", "OperatorNot", "OpEQ", "OpNE",
            "OpGT", "OpGE", "OpLT", "OpLE", "Ternary", "Elvis", "InlineList");

    boolean valid(SpelNode node, Map<String, AbacFunctionResolver> functions) {
        if (node instanceof Literal literal && !(literal.getLiteralValue().getValue() instanceof Boolean)) {
            return false;
        }
        return validNode(node, functions);
    }

    private boolean validNode(SpelNode node, Map<String, AbacFunctionResolver> functions) {
        if (node instanceof PropertyOrFieldReference property) {
            return !Set.of("class", "classLoader", "declaringClass").contains(property.getName());
        }
        if (node instanceof Indexer && (node.getChildCount() != 1 || !(node.getChild(0) instanceof Literal))) {
            return false;
        }
        if (node instanceof MethodReference method && !validMethod(method, functions)) {
            return false;
        }
        if (!(node instanceof Literal || node instanceof VariableReference || node instanceof CompoundExpression
                || node instanceof Indexer || node instanceof MethodReference
                || OPERATORS.contains(node.getClass().getSimpleName()))) {
            return false;
        }
        if (node instanceof CompoundExpression compound
                && compound.getChild(0) instanceof PropertyOrFieldReference root && !ROOTS.contains(root.getName())) {
            return false;
        }
        return IntStream.range(0, node.getChildCount()).allMatch(index -> validNode(node.getChild(index), functions));
    }

    private boolean validMethod(MethodReference method, Map<String, AbacFunctionResolver> functions) {
        final var resolver = functions.get(method.getName());
        if (resolver == null) {
            return AbacValueMethodResolver.METHODS.contains(method.getName());
        }
        if (!(resolver instanceof AbacSecurityFunctionResolver)) {
            return true;
        }
        return AbacSecurityFunctionResolver.acceptsCount(method.getName(), method.getChildCount())
                && IntStream.range(0, method.getChildCount()).mapToObj(method::getChild)
                .filter(Literal.class::isInstance).map(Literal.class::cast)
                .allMatch(argument -> argument.getLiteralValue().getValue() instanceof String);
    }

    void references(SpelNode node, List<String> references) {
        if (node instanceof CompoundExpression) {
            final StringBuilder path = new StringBuilder();
            for (int index = 0; index < node.getChildCount(); index++) {
                final SpelNode child = node.getChild(index);
                if (child instanceof VariableReference || child instanceof PropertyOrFieldReference) {
                    if (!path.isEmpty()) { path.append('.'); }
                    path.append(child.toStringAST().replace("?.", ""));
                } else if (child instanceof Indexer && child.getChild(0) instanceof Literal literal) {
                    path.append('.').append(literal.getLiteralValue().getValue());
                } else {
                    references(child, references);
                }
            }
            if (!path.isEmpty()) { references.add(path.toString()); }
            return;
        }
        if (node instanceof VariableReference || node instanceof PropertyOrFieldReference) {
            references.add(node.toStringAST());
        }
        IntStream.range(0, node.getChildCount()).forEach(index -> references(node.getChild(index), references));
    }

    void variableReferences(SpelNode node, Map<String, String> replacements, List<SpelNode> references) {
        if (node instanceof VariableReference && replacements.containsKey(node.toStringAST())) {
            references.add(node);
        }
        IntStream.range(0, node.getChildCount())
                .forEach(index -> variableReferences(node.getChild(index), replacements, references));
    }
}
