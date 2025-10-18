(defproject clojure-ext-proc "0.1.0-SNAPSHOT"
  :description "FIXME: write description"
  :url "https://example.com/FIXME"
  :license {:name "EPL-2.0 OR GPL-2.0-or-later WITH Classpath-exception-2.0"
            :url "https://www.eclipse.org/legal/epl-2.0/"}
  :dependencies [[org.clojure/clojure "1.12.2"]
                 [io.grpc/grpc-netty "1.76.0"]
                 [io.grpc/grpc-stub "1.76.0"]
                 [io.grpc/grpc-protobuf "1.76.0"]
                 [com.google.protobuf/protobuf-java "4.33.0"]
                 [javax.annotation/javax.annotation-api "1.3.2"]
                 [io.envoyproxy.controlplane/api "1.0.49"]

                 ;; testing
                 [org.wiremock/wiremock-standalone "3.13.1"]
                 [org.wiremock/wiremock-grpc-extension "0.11.0"]]
  :main ^:skip-aot clojure-ext-proc.server
  :target-path "target/%s"
  :profiles {:uberjar {:aot :all
                       :jvm-opts ["-Dclojure.compiler.direct-linking=true"]}})
