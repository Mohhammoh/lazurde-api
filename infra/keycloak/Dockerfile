FROM quay.io/keycloak/keycloak:26.8.4
COPY --chown=keycloak:keycloak lazurde-dev-realm.json /opt/keycloak/seed/lazurde-dev-realm.json
COPY --chown=keycloak:keycloak start-local.sh /opt/keycloak/start-local.sh
ENTRYPOINT ["/bin/bash", "/opt/keycloak/start-local.sh"]
CMD ["start-dev", "--import-realm"]
