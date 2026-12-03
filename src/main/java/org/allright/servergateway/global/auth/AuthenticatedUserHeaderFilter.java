package org.allright.servergateway.global.auth;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.annotation.Order;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Component
@Order(-1)
public class AuthenticatedUserHeaderFilter implements GlobalFilter {
    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        var cleanExchange = exchange.mutate()
                .request(request ->
                        request.headers(headers -> {
                            headers.remove(AuthHeaders.EMPLOYEE_NUMBER);
                            headers.remove(AuthHeaders.ROLE);
                            headers.remove(AuthHeaders.TENANCY_TYPE);
                            headers.remove(AuthHeaders.TENANCY_CODE);
                            headers.remove(AuthHeaders.WORK_CONTEXT);
                        }))
                .build();
        return exchange.getPrincipal()
                .ofType(JwtAuthenticationToken.class)
                .map(authentication -> {
                    var jwt = authentication.getToken();
                    return cleanExchange.mutate()
                            .request(request -> request.headers(headers -> {
                                headers.set(AuthHeaders.EMPLOYEE_NUMBER, jwt.getSubject());
                                headers.set(AuthHeaders.ROLE, jwt.getClaimAsString("role"));
                                headers.set(AuthHeaders.TENANCY_TYPE, jwt.getClaimAsString("tenancyType"));
                                headers.set(AuthHeaders.TENANCY_CODE, jwt.getClaimAsString("tenancyCode"));
                                headers.set(AuthHeaders.WORK_CONTEXT, jwt.getClaimAsString("workContext"));
                            }))
                            .build();
                })
                .defaultIfEmpty(cleanExchange)
                .flatMap(chain::filter);
    }

}
