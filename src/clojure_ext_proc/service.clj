(ns clojure-ext-proc.service
  (:require
   [clojure.string :as str])
  (:import
    (io.envoyproxy.envoy.config.core.v3 HeaderValue HeaderValueOption HeaderValueOption$HeaderAppendAction)
    (io.envoyproxy.envoy.service.ext_proc.v3 CommonResponse ExternalProcessorGrpc$ExternalProcessorImplBase HeaderMutation HeadersResponse ProcessingResponse)
    (io.grpc BindableService)
    (io.grpc.stub StreamObserver)))

(def odd "1")
(def even "0")
(def invalid "-1")

(defn check-odd-even
  "Splits a string by dash and returns whether the second item is odd or even.
   Returns :odd, :even, or :invalid if parsing fails or insufficient parts."
  [input-str]
  (let [parts (str/split input-str #"-")]
    (if (= (count parts) 2)
      (try
        (let [second-num (Integer/parseInt (second parts))]
          (if (even? second-num)
            even
            odd))
        (catch NumberFormatException _
          invalid))
      invalid)))

(defn get-header-value
  "Extracts a header value from the request headers by key (case-insensitive).
   Returns the header value as a string or nil if not found."
  [request header-key]
  (when (.hasRequestHeaders request)
    (let [headers (.getRequestHeaders request)
          headerList (.getHeadersList (.getHeaders headers))]
      (some (fn [^HeaderValue header]
              (when (= (str/lower-case header-key)
                       (str/lower-case (.getKey header)))
                (str (.toStringUtf8 (.getRawValue header)))))
            headerList))))

(defn calculate-routing-hash
  "Calculates the routing hash based on the header value.
   Returns the hash value or invalid if header is not present."
  [routing-header-value]
  (if routing-header-value
    (check-odd-even routing-header-value)
    invalid))

(defn build-header-mutation
  "Builds a HeaderMutation to set the x-nu-hash header with the given value."
  [header-value]
  (-> (HeaderMutation/newBuilder)
      (.addSetHeaders (-> (HeaderValueOption/newBuilder)
                          (.setHeader (-> (HeaderValue/newBuilder)
                                          (.setKey "x-nu-hash")
                                          (.setRawValue (com.google.protobuf.ByteString/copyFromUtf8 header-value))))
                          (.setAppendAction HeaderValueOption$HeaderAppendAction/OVERWRITE_IF_EXISTS_OR_ADD)
                          (.build)))
      (.build)))

(defn build-common-response
  "Builds a CommonResponse with header mutation and route cache clearing."
  [header-mutation]
  (-> (CommonResponse/newBuilder)
      (.setClearRouteCache true)
      (.setHeaderMutation header-mutation)
      (.build)))

(defn build-headers-response
  "Builds a HeadersResponse with the given CommonResponse."
  [common-response]
  (-> (HeadersResponse/newBuilder)
      (.setResponse common-response)
      (.build)))

(defn build-processing-response
  "Builds a ProcessingResponse with the given HeadersResponse."
  [headers-response]
  (-> (ProcessingResponse/newBuilder)
      (.setRequestHeaders headers-response)
      (.build)))

(defn build-process-service
  ^BindableService [{:keys [grpc-channel] :as deps}]
  (proxy
   [ExternalProcessorGrpc$ExternalProcessorImplBase]
   []
    (process [^StreamObserver response-observer]
      ;; Return a StreamObserver that will receive ProcessingRequest objects
      (reify StreamObserver
        (onNext [_ request]
          (println "Handling request /process in gRPC server")

          (let [routing-header-value (get-header-value request "x-nu-routing")
                routing-hash (calculate-routing-hash routing-header-value)
                header-mutation (build-header-mutation routing-hash)
                common-response (build-common-response header-mutation)
                headers-response (build-headers-response common-response)
                response (build-processing-response headers-response)]
            (.onNext response-observer response)
            (.onCompleted response-observer)))

        (onError [_ throwable]
          (println "Error in stream:" (.getMessage throwable)))

        (onCompleted [_]
          (println "Stream completed"))))))
