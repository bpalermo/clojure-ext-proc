(ns clojure-ext-proc.server
  (:gen-class)
  (:require [clojure-ext-proc.service :as service])
  (:import (clojure.lang IDeref)
           (io.grpc BindableService ManagedChannel ManagedChannelBuilder Server ServerBuilder)
           (java.io Closeable)))

;; README

;; Source of truth for API is proto folder, a gRPC service is defined in `hello_service.proto`
;; By running `buf generate` it will use Protobuf compiler to generate Java classes (or other languages if specified)
;; `buf lint` could be used to detect naming issues, etc.

;; The most important feature is to detect breaking changes with `buf breaking ...`, more about options: https://buf.build/docs/reference/inputs

;; All those Buf CLI steps should be part of checks in CI, so we protected against breaking changes merges.
;; If API is under development there is a concept unstable API that allow all changes.

;; Other benefit is that same code will be used in clients for gRPC requests, but also could be used in tests.
;; No more duplicating and guessing API format in the tests.

;; Try by running `lein run`, it will start gRPC server on 9001 and do a delayed call to Hello RPC

(defn create-grpc-channel
  [{:keys [host port]}]
  (-> (ManagedChannelBuilder/forAddress host port)
      (.usePlaintext)
      (.build)))

;; gRPC Server implementation: https://github.com/otwieracz/clj-grpc/blob/master/src/clj/clj_grpc/server.clj

(defn create-grpc-server
  [{:keys [process-service]}]
  (let [^Server grpc-server (-> (ServerBuilder/forPort 9901)
                                ;; Multiple gRPC services could be added here, allowing modular code
                                (.addService ^BindableService process-service)
                                (.build))]
    (.start grpc-server)
    grpc-server))

(defn closeable
  ([value] (closeable value identity))
  ([value close] (reify
                   IDeref
                   (deref [_] value)
                   Closeable
                   (close [_] (close value)))))

(defn run-system
  []
  (with-open [grpc-channel (closeable
                             (create-grpc-channel {:host "localhost"
                                                   :port 9901})
                             (fn [^ManagedChannel channel]
                               (.shutdown channel)))
              process-service (closeable
                              (service/build-process-service {:grpc-channel @grpc-channel}))
              grpc-server (closeable
                            (create-grpc-server
                              {:process-service @process-service})
                            (fn [grpc-server]
                              (.shutdown grpc-server)))]
    (println "System started")

    ;; Delay call to the gRPC server
    (.awaitTermination @grpc-server)))

(defn -main
  []
  (run-system))
