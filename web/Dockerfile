# syntax=docker/dockerfile:1

FROM httpd:2.4

# [Apache 설정] 비root 로 열 수 있는 8080 포트를 쓰고, 프록시 모듈과 petclinic.conf 를 켠다
RUN sed -i \
      -e 's/^Listen 80$/Listen 8080/' \
      -e 's/^#\(LoadModule proxy_module modules\/mod_proxy.so\)/\1/' \
      -e 's/^#\(LoadModule proxy_http_module modules\/mod_proxy_http.so\)/\1/' \
      conf/httpd.conf \
 && echo 'Include conf/extra/petclinic.conf' >> conf/httpd.conf \
 && chown -R 10001:10001 logs
COPY petclinic.conf conf/extra/petclinic.conf

# [정적 화면]
RUN rm -f htdocs/index.html
COPY htdocs/ htdocs/

# [WAS 주소의 기본값] k8s 에서는 Service was 가 80 으로 받는다
ENV WAS_URL=http://was

USER 10001:10001
EXPOSE 8080
